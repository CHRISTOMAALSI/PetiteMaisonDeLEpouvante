import { computed, DestroyRef, effect, inject, Injectable, signal } from '@angular/core';

import { TrocApiService } from '../../features/annonces/troc-api.service';
import { NotificationsApiService } from '../../features/mon-espace/notifications-api.service';
import { SessionService } from '../auth/session.service';

/** Rafraîchissement des pastilles toutes les 30 secondes, tant que le membre est connecté. */
export const INTERVALLE_COMPTEUR_MS = 30_000;

/** Notifications et messages non lus (US15), affichés en pastilles dans l'en-tête. */
@Injectable({ providedIn: 'root' })
export class CompteurNotificationsService {
  private readonly api = inject(NotificationsApiService);
  private readonly troc = inject(TrocApiService);
  private readonly session = inject(SessionService);

  readonly nonLues = signal(0);
  readonly messagesNonLus = signal(0);
  /** Pastille du bouton du compte : tout ce qui attend le membre */
  readonly total = computed(() => this.nonLues() + this.messagesNonLus());

  constructor() {
    let minuterie: ReturnType<typeof setInterval> | undefined;
    effect(() => {
      clearInterval(minuterie);
      if (this.session.connecte()) {
        this.rafraichir();
        minuterie = setInterval(() => this.rafraichir(), INTERVALLE_COMPTEUR_MS);
      } else {
        this.nonLues.set(0);
        this.messagesNonLus.set(0);
      }
    });
    inject(DestroyRef).onDestroy(() => clearInterval(minuterie));
  }

  rafraichir(): void {
    // Pastilles non essentielles : une erreur passagère ne doit pas gêner la navigation
    this.api.mesNotifications().subscribe({
      next: (r) => this.nonLues.set(r.nonLues),
      error: () => undefined,
    });
    this.rafraichirMessages();
  }

  rafraichirMessages(): void {
    this.troc.messagesNonLus().subscribe({
      next: (n) => this.messagesNonLus.set(n),
      error: () => undefined,
    });
  }
}
