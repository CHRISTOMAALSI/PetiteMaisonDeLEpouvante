import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';

import { SessionService } from './core/auth/session.service';
import { Entete } from './core/layout/entete/entete';
import { PiedDePage } from './core/layout/pied-de-page/pied-de-page';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Entete, PiedDePage],
  template: `
    <a href="#contenu" class="lien-evitement">Aller au contenu</a>
    <app-entete />
    <main id="contenu" tabindex="-1">
      <router-outlet />
    </main>
    <app-pied-de-page />
  `,
})
export class App {
  constructor() {
    // Retour d'une action de compte faite dans Keycloak (profil, mot de passe)
    inject(SessionService).reprendreApresActionDeCompte();
  }
}
