import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormGroup, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { CompteurNotificationsService } from '../../core/notifications/compteur-notifications.service';
import { traduireErreur } from '../../shared/erreurs';
import { Categorie, MesNotifications, MonAnnonce, Page, StatutAnnonce } from '../../shared/modeles';
import { TrocApiService } from '../annonces/troc-api.service';
import { NotificationsApiService } from './notifications-api.service';

/**
 * US4 : choisir ses centres d'intérêt. US5 : consulter ses notifications et les marquer lues.
 * US12 : retrouver ses annonces et clôturer celles qui ont trouvé preneur.
 */
@Component({
  selector: 'app-mon-espace',
  imports: [DatePipe, ReactiveFormsModule, RouterLink],
  templateUrl: './mon-espace.html',
  styleUrl: './mon-espace.scss',
})
export class MonEspace implements OnInit {
  private readonly troc = inject(TrocApiService);
  private readonly api = inject(NotificationsApiService);
  private readonly compteur = inject(CompteurNotificationsService);

  protected readonly categories = signal<Categorie[]>([]);
  protected readonly choisies = signal<ReadonlySet<string>>(new Set());
  protected readonly messageCentres = signal<{ texte: string; erreur: boolean } | null>(null);
  protected readonly enregistrement = signal(false);
  /** Gère l'envoi sans rechargement de page ; la sélection elle-même est dans le signal « choisies » */
  protected readonly formulaireCentres = new FormGroup({});

  protected readonly notifications = signal<MesNotifications | null>(null);
  protected readonly erreurNotifications = signal<string | null>(null);

  protected readonly mesAnnonces = signal<Page<MonAnnonce> | null>(null);
  protected readonly erreurAnnonces = signal<string | null>(null);
  /** Annonce dont la clôture attend une confirmation */
  protected readonly aConfirmer = signal<string | null>(null);
  protected readonly libellesStatut: Record<StatutAnnonce, string> = {
    PUBLIEE: 'Publiée',
    CLOTUREE: 'Clôturée',
    RETIREE: 'Retirée par la modération',
  };

  ngOnInit(): void {
    this.troc.categories().subscribe({ next: (c) => this.categories.set(c), error: () => undefined });
    this.api.centresInteret().subscribe({
      next: (c) => this.choisies.set(new Set(c)),
      error: (e) => this.messageCentres.set({ texte: traduireErreur(e).message, erreur: true }),
    });
    this.chargerNotifications(0);
    this.chargerMesAnnonces(0);
  }

  protected basculer(code: string, coche: boolean): void {
    const suivantes = new Set(this.choisies());
    if (coche) {
      suivantes.add(code);
    } else {
      suivantes.delete(code);
    }
    this.choisies.set(suivantes);
    this.messageCentres.set(null);
  }

  protected enregistrer(): void {
    this.enregistrement.set(true);
    this.api.enregistrerCentresInteret([...this.choisies()]).subscribe({
      next: (c) => {
        this.choisies.set(new Set(c));
        this.messageCentres.set({ texte: 'Vos centres d’intérêt sont enregistrés.', erreur: false });
        this.enregistrement.set(false);
      },
      error: (e) => {
        this.messageCentres.set({ texte: traduireErreur(e).message, erreur: true });
        this.enregistrement.set(false);
      },
    });
  }

  protected chargerNotifications(page: number): void {
    this.api.mesNotifications(page).subscribe({
      next: (r) => {
        this.notifications.set(r);
        this.erreurNotifications.set(null);
      },
      error: (e) => this.erreurNotifications.set(traduireErreur(e).message),
    });
  }

  protected marquerLue(id: string): void {
    this.api.marquerLue(id).subscribe({
      next: () => {
        this.chargerNotifications(this.notifications()?.page ?? 0);
        this.compteur.rafraichir();
      },
      error: (e) => this.erreurNotifications.set(traduireErreur(e).message),
    });
  }

  protected chargerMesAnnonces(page: number): void {
    this.troc.mesAnnonces(page).subscribe({
      next: (r) => {
        this.mesAnnonces.set(r);
        this.erreurAnnonces.set(null);
      },
      error: (e) => this.erreurAnnonces.set(traduireErreur(e).message),
    });
  }

  protected cloturer(id: string): void {
    this.troc.cloturer(id).subscribe({
      next: () => {
        this.aConfirmer.set(null);
        this.chargerMesAnnonces(this.mesAnnonces()?.page ?? 0);
      },
      error: (e) => {
        this.aConfirmer.set(null);
        this.erreurAnnonces.set(traduireErreur(e).message);
      },
    });
  }
}
