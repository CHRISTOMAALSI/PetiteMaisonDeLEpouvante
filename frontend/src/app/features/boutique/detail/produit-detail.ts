import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { SessionService } from '../../../core/auth/session.service';
import { traduireErreur } from '../../../shared/erreurs';
import { EurosPipe } from '../../../shared/euros.pipe';
import { Illustration, motifCategorie } from '../../../shared/illustration/illustration';
import { Categorie, Produit } from '../../../shared/modeles';
import { CatalogueApiService } from '../catalogue-api.service';

/**
 * Détail d'un produit (US6). Un membre connecté choisit la quantité, puis passe à la page de
 * paiement (US8).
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
  private readonly router = inject(Router);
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
  protected readonly quantites = computed(() =>
    Array.from({ length: this.quantiteMax() }, (_, i) => i + 1),
  );
  protected readonly quantite = new FormControl(1, {
    nonNullable: true,
    validators: [Validators.min(1)],
  });
  protected readonly formulaireCommande = new FormGroup({ quantite: this.quantite });
  ngOnInit(): void {
    this.api
      .categories()
      .subscribe({ next: (c) => this.categories.set(c), error: () => undefined });
    this.api.produit(this.id()).subscribe({
      next: (p) => this.produit.set(p),
      error: (e) => this.erreur.set(traduireErreur(e).message),
    });
  }

  protected libelle(code: string): string {
    return this.categories().find((c) => c.code === code)?.libelle ?? code;
  }

  protected commander(): void {
    this.router.navigate(['/paiement', this.id()], {
      queryParams: { quantite: Number(this.quantite.value) },
    });
  }
}
