import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { traduireErreur } from '../../shared/erreurs';
import { EurosPipe } from '../../shared/euros.pipe';
import { Commande, MotifRefus, Page, StatutCommande } from '../../shared/modeles';
import { CommandesApiService } from './commandes-api.service';

/** Rafraîchissement tant qu'une commande attend la réponse du catalogue (quelques secondes) */
export const INTERVALLE_SUIVI_MS = 2_000;
/** Au-delà (30 s), on arrête : le membre peut recharger la page */
export const ESSAIS_SUIVI_MAX = 15;

/** US10 : suivre ses commandes, les plus récentes d'abord, avec leur statut. */
@Component({
  selector: 'app-mes-commandes',
  imports: [EurosPipe, DatePipe, RouterLink],
  templateUrl: './mes-commandes.html',
  styleUrl: './mes-commandes.scss',
})
export class MesCommandes implements OnInit {
  private readonly api = inject(CommandesApiService);

  protected readonly resultat = signal<Page<Commande> | null>(null);
  protected readonly erreur = signal<string | null>(null);
  /** Message transmis par la page précédente (après une commande) */
  protected readonly information = signal<string | null>(
    (globalThis.history?.state as { message?: string } | undefined)?.message ?? null,
  );

  private page = 0;
  private essais = 0;
  private minuterie: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.minuterie));
  }

  ngOnInit(): void {
    this.charger(0);
  }

  protected charger(page: number): void {
    clearTimeout(this.minuterie);
    this.page = page;
    this.essais = 0;
    this.rafraichir();
  }

  private rafraichir(): void {
    this.api.mesCommandes(this.page).subscribe({
      next: (r) => {
        this.resultat.set(r);
        this.erreur.set(null);
        if (r.contenu.some((c) => c.statut === 'EN_ATTENTE') && this.essais < ESSAIS_SUIVI_MAX) {
          this.essais++;
          this.minuterie = setTimeout(() => this.rafraichir(), INTERVALLE_SUIVI_MS);
        }
      },
      error: (e) => this.erreur.set(traduireErreur(e).message),
    });
  }

  protected statut(statut: StatutCommande): string {
    return { EN_ATTENTE: 'En cours de confirmation', CONFIRMEE: 'Confirmée', REFUSEE: 'Refusée' }[statut];
  }

  /** Ce que le statut veut dire pour le membre (le statut REFUSEE est expliqué par son motif) */
  protected explication(statut: StatutCommande): string {
    return statut === 'EN_ATTENTE'
      ? 'Nous vérifions le stock et la quantité autorisée : cela prend quelques secondes.'
      : 'Le produit vous est réservé et le paiement (simulé) est accepté : votre achat est validé.';
  }

  protected motif(motif: MotifRefus | null): string {
    switch (motif) {
      case 'RUPTURE':
        return 'le produit est en rupture de stock.';
      case 'LIMITE_PAR_CLIENT':
        return 'vous avez atteint la quantité maximale autorisée pour ce produit.';
      case 'PRODUIT_INCONNU':
        return "ce produit n'est plus proposé.";
      default:
        return '';
    }
  }
}
