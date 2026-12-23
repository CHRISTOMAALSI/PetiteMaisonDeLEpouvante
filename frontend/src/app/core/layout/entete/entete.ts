import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

import { SessionService } from '../../auth/session.service';
import { APP_CONFIG } from '../../config/app-config';
import { CompteurNotificationsService } from '../../notifications/compteur-notifications.service';

@Component({
  selector: 'app-entete',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './entete.html',
  styleUrl: './entete.scss',
})
export class Entete {
  protected readonly session = inject(SessionService);
  protected readonly compteur = inject(CompteurNotificationsService);

  /**
   * Console de compte de Keycloak : profil, mot de passe, sessions et suppression du compte.
   * Les paramètres referrer affichent un lien de retour vers la plateforme.
   */
  protected readonly lienCompte = (() => {
    const { authority, clientId } = inject(APP_CONFIG).oidc;
    const retour = encodeURIComponent(globalThis.location?.origin ?? '');
    return `${authority}/account?referrer=${encodeURIComponent(clientId)}&referrer_uri=${retour}`;
  })();
}
