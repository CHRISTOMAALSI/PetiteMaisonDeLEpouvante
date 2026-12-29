import {
  Component, computed, effect, ElementRef, inject, InjectionToken, input, OnInit, signal, viewChild,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { forkJoin, timer } from 'rxjs';

import { SessionService } from '../../../core/auth/session.service';
import { traduireErreur } from '../../../shared/erreurs';
import { EurosPipe } from '../../../shared/euros.pipe';
import { Illustration, motifCategorie } from '../../../shared/illustration/illustration';
import { Categorie, Produit } from '../../../shared/modeles';
import { CommandesApiService } from '../../mes-commandes/commandes-api.service';
import { CatalogueApiService } from '../catalogue-api.service';

/**
 * Durée minimale d'affichage de la fenêtre « Paiement en cours » : le paiement est simulé
 * (toujours accepté, aucune donnée bancaire), mais le client voit qu'il se passe quelque chose.
 */
export const DUREE_PAIEMENT_SIMULE_MS = new InjectionToken<number>('DUREE_PAIEMENT_SIMULE_MS', {
  factory: () => 1500,
});

/**
 * Détail d'un produit (US6) et commande par un membre connecté (US8).
 * Une seule commande par clic : le bouton est bloqué et une fenêtre de paiement couvre la page
 * jusqu'à la réponse, ce qui empêche un double clic de créer deux commandes.
 */
@Component({
  selector: 'app-produit-detail',
  imports: [EurosPipe, ReactiveFormsModule, RouterLink, Illustration],
  templateUrl: './produit-detail.html',
  styleUrl: './produit-detail.scss',
})
export class ProduitDetail implements OnInit {
  /** Illustration de la catégorie, pour un produit sans photo */
  protected readonly motif = motifCategorie;

  protected readonly api = inject(CatalogueApiService);
  private readonly commandes = inject(CommandesApiService);
  private readonly router = inject(Router);
  private readonly dureePaiement = inject(DUREE_PAIEMENT_SIMULE_MS);
  protected readonly session = inject(SessionService);

  /** Identifiant lu dans l'adresse (/boutique/:id) */
  readonly id = input.required<string>();

  protected readonly produit = signal<Produit | null>(null);
  protected readonly categories = signal<Categorie[]>([]);
  protected readonly erreur = signal<string | null>(null);

  /** Quantité proposée : jusqu'à la limite par client, sans dépasser le stock affiché */
  protected readonly quantiteMax = computed(() => {
    const p = this.produit();
    return p ? Math.min(p.limiteParClient, p.stock) : 0;
  });
  protected readonly quantites = computed(() => Array.from({ length: this.quantiteMax() }, (_, i) => i + 1));
  protected readonly quantite = new FormControl(1, { nonNullable: true, validators: [Validators.min(1)] });
  protected readonly formulaireCommande = new FormGroup({ quantite: this.quantite });
  protected readonly erreurCommande = signal<string | null>(null);
  protected readonly envoiEnCours = signal(false);
  /** Montant affiché dans la fenêtre de paiement (le serveur fixe le prix réel) */
  protected readonly montant = signal(0);

  /** La fenêtre de paiement reçoit le focus : un lecteur d'écran annonce le paiement en cours */
  private readonly fenetrePaiement = viewChild<ElementRef<HTMLElement>>('fenetrePaiement');

  constructor() {
    effect(() => this.fenetrePaiement()?.nativeElement.focus());
  }

  ngOnInit(): void {
    this.api.categories().subscribe({ next: (c) => this.categories.set(c), error: () => undefined });
    this.api.produit(this.id()).subscribe({
      next: (p) => this.produit.set(p),
      error: (e) => this.erreur.set(traduireErreur(e).message),
    });
  }

  protected libelle(code: string): string {
    return this.categories().find((c) => c.code === code)?.libelle ?? code;
  }

  protected commander(): void {
    if (this.envoiEnCours()) {
      return;
    }
    const quantite = Number(this.quantite.value);
    this.montant.set((this.produit()?.prixCentimes ?? 0) * quantite);
    this.envoiEnCours.set(true);
    this.erreurCommande.set(null);
    forkJoin([this.commandes.commander(this.id(), quantite), timer(this.dureePaiement)]).subscribe({
      next: () =>
        this.router.navigate(['/mes-commandes'], {
          state: { message: 'Commande enregistrée : elle est en cours de confirmation.' },
        }),
      error: (e) => {
        const erreur = traduireErreur(e);
        this.erreurCommande.set(erreur.champs['quantite'] ?? erreur.message);
        this.envoiEnCours.set(false);
      },
    });
  }
}
