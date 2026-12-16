import { DestroyRef, effect, inject, Injectable, signal } from '@angular/core';

import { NotificationsApiService } from '../../features/mon-espace/notifications-api.service';
import { SessionService } from '../auth/session.service';

/** Rafraîchissement du badge toutes les 30 secondes, tant que le membre est connecté. */
export const INTERVALLE_COMPTEUR_MS = 30_000;

/** Nombre de notifications non lues, affiché dans l'en-tête. */
@Injectable({ providedIn: 'root' })
export class CompteurNotificationsService {
  private readonly api = inject(NotificationsApiService);
  private readonly session = inject(SessionService);

  readonly nonLues = signal(0);

  constructor() {
    let minuterie: ReturnType<typeof setInterval> | undefined;
    effect(() => {
      clearInterval(minuterie);
      if (this.session.connecte()) {
        this.rafraichir();
        minuterie = setInterval(() => this.rafraichir(), INTERVALLE_COMPTEUR_MS);
      } else {
        this.nonLues.set(0);
      }
    });
    inject(DestroyRef).onDestroy(() => clearInterval(minuterie));
  }

  rafraichir(): void {
    this.api.mesNotifications().subscribe({
      next: (r) => this.nonLues.set(r.nonLues),
      // Badge non essentiel : une erreur passagère ne doit pas gêner la navigation
      error: () => undefined,
    });
  }
}
