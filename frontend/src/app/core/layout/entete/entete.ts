import { Component, ElementRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { filter } from 'rxjs';

import { SessionService } from '../../auth/session.service';
import { APP_CONFIG } from '../../config/app-config';
import { CompteurNotificationsService } from '../../notifications/compteur-notifications.service';

@Component({
  selector: 'app-entete',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './entete.html',
  styleUrl: './entete.scss',
  host: {
    '(document:click)': 'clicDansLaPage($event)',
    '(document:keydown.escape)': 'fermerCompte()',
  },
})
export class Entete {
  protected readonly session = inject(SessionService);
  protected readonly compteur = inject(CompteurNotificationsService);

  /** Menu déroulant des petits écrans ; sans effet visible sur grand écran */
  protected readonly menuOuvert = signal(false);

  /** Menu du compte (Mon espace, Mes commandes, Gestion, Mon compte, déconnexion) sur grand écran */
  protected readonly compteOuvert = signal(false);

  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  constructor() {
    // Le menu se referme dès qu'on change de page
    inject(Router)
      .events.pipe(
        filter((e) => e instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        this.menuOuvert.set(false);
        this.compteOuvert.set(false);
      });
  }

  protected basculerMenu(): void {
    this.menuOuvert.update((ouvert) => !ouvert);
  }

  protected basculerCompte(): void {
    this.compteOuvert.update((ouvert) => !ouvert);
  }

  /** Échap : referme le menu du compte et rend le focus à son bouton */
  protected fermerCompte(): void {
    if (this.compteOuvert()) {
      this.compteOuvert.set(false);
      this.hote.nativeElement.querySelector<HTMLButtonElement>('.bouton-compte')?.focus();
    }
  }

  /** Un clic en dehors du menu du compte le referme */
  protected clicDansLaPage(evenement: MouseEvent): void {
    const compte = this.hote.nativeElement.querySelector('.compte');
    if (this.compteOuvert() && !compte?.contains(evenement.target as Node)) {
      this.compteOuvert.set(false);
    }
  }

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
