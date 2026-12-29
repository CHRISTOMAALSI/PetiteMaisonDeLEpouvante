import { Component, computed, inject, signal } from '@angular/core';

import { SessionService } from '../../core/auth/session.service';
import { APP_CONFIG } from '../../core/config/app-config';

/** Libellés des rôles affichés au membre (les rôles techniques de Keycloak sont ignorés) */
const LIBELLES_ROLES: Record<string, string> = {
  MEMBRE: 'Membre',
  MODERATEUR: 'Modérateur',
  GESTIONNAIRE: 'Gestionnaire de la boutique',
};

/**
 * US11 : « Mon compte » dans le site. Le profil est affiché ici ; les modifications passent par les
 * formulaires de Keycloak aux couleurs du site (le mot de passe n'est jamais saisi dans l'application).
 */
@Component({
  selector: 'app-mon-compte',
  templateUrl: './mon-compte.html',
  styleUrl: './mon-compte.scss',
})
export class MonCompte {
  protected readonly session = inject(SessionService);

  protected readonly roles = computed(() =>
    this.session
      .roles()
      .filter((r) => r in LIBELLES_ROLES)
      .map((r) => LIBELLES_ROLES[r]),
  );

  /** Suppression du compte : demande une confirmation avant de partir vers Keycloak */
  protected readonly confirmationSuppression = signal(false);

  /** Sessions ouvertes et appareils connectés : page de la console de compte de Keycloak */
  protected readonly lienSessions = (() => {
    const { authority, clientId } = inject(APP_CONFIG).oidc;
    const retour = encodeURIComponent(`${globalThis.location?.origin ?? ''}/mon-compte`);
    return `${authority}/account/account-security/device-activity?referrer=${encodeURIComponent(clientId)}&referrer_uri=${retour}`;
  })();
}
