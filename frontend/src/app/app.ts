import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

import { Entete } from './core/layout/entete/entete';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Entete],
  template: `
    <a href="#contenu" class="lien-evitement">Aller au contenu</a>
    <app-entete />
    <main id="contenu" tabindex="-1">
      <router-outlet />
    </main>
  `,
})
export class App {}
