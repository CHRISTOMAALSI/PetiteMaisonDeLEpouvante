import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { configTest } from '../../../../testing/config-test';
import { SessionService } from '../../auth/session.service';
import { CompteurNotificationsService } from '../../notifications/compteur-notifications.service';
import { Entete } from './entete';

describe('Entete', () => {
  const session = {
    connecte: signal(false),
    pseudo: signal('lucie'),
    estModerateur: signal(false),
    estGestionnaire: signal(false),
    seConnecter: vi.fn(),
    seDeconnecter: vi.fn(),
  };
  const nonLues = signal(0);
  const messagesNonLus = signal(0);
  const compteur = { nonLues, messagesNonLus, total: computed(() => nonLues() + messagesNonLus()) };

  beforeEach(() => {
    session.connecte.set(false);
    session.estModerateur.set(false);
    session.estGestionnaire.set(false);
    compteur.nonLues.set(0);
    compteur.messagesNonLus.set(0);
    vi.clearAllMocks();
    TestBed.configureTestingModule({
      imports: [Entete],
      providers: [
        provideRouter([{ path: 'boutique', children: [] }]),
        configTest,
        { provide: SessionService, useValue: session },
        { provide: CompteurNotificationsService, useValue: compteur },
      ],
    });
  });

  async function afficher(): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(Entete);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('propose seulement les annonces, la boutique, le journal et la connexion à un visiteur', async () => {
    const page = await afficher();

    expect(page.querySelector('a.logo')?.getAttribute('href')).toBe('/');
    expect(page.querySelector('a[href="/articles"]')?.textContent).toContain('Le journal');

    expect(page.textContent).toContain('Annonces');
    expect(page.querySelector('a[href="/boutique"]')?.textContent).toContain('Boutique');
    expect(page.textContent).not.toContain('Publier');
    expect(page.textContent).not.toContain('Mon espace');
    expect(page.textContent).not.toContain('Mes commandes');
    page.querySelector<HTMLButtonElement>('.compte button')?.click();
    expect(session.seConnecter).toHaveBeenCalled();
  });

  it('affiche le pseudo, les liens membres et la déconnexion à un membre connecté', async () => {
    session.connecte.set(true);
    const page = await afficher();

    expect(page.textContent).toContain('Bonjour lucie');
    expect(page.querySelector('nav')?.textContent).toContain('Publier');
    expect(page.textContent).toContain('Publier');
    expect(page.textContent).toContain('Mon espace');
    expect(page.querySelector('a[href="/mes-commandes"]')?.textContent).toContain('Mes commandes');
    expect(page.textContent).not.toContain('modérateur');
    expect(page.querySelector('a[href="/gestion-boutique"]')).toBeNull();
    page.querySelector<HTMLButtonElement>('.deconnexion')?.click();
    expect(session.seDeconnecter).toHaveBeenCalled();
  });

  it('propose la page Mon compte du site à un membre connecté', async () => {
    session.connecte.set(true);
    const lien = (await afficher()).querySelector<HTMLAnchorElement>('a.lien-compte');

    expect(lien?.textContent).toContain('Mon compte');
    expect(lien?.getAttribute('href')).toBe('/mon-compte');
  });

  it('ne propose pas le lien Mon compte à un visiteur', async () => {
    expect((await afficher()).querySelector('a.lien-compte')).toBeNull();
  });

  it('signale le rôle de modérateur', async () => {
    session.connecte.set(true);
    session.estModerateur.set(true);

    expect((await afficher()).textContent).toContain('modérateur');
  });

  it('propose la gestion de la boutique au gestionnaire', async () => {
    session.connecte.set(true);
    session.estGestionnaire.set(true);

    expect((await afficher()).querySelector('a[href="/gestion-boutique"]')?.textContent).toContain(
      'Gestion',
    );
  });

  it('affiche le nombre de notifications non lues, avec un texte pour les lecteurs d’écran', async () => {
    session.connecte.set(true);
    compteur.nonLues.set(2);
    const page = await afficher();
    const badge = page.querySelector('#panneau-compte .badge');
    const badgeBouton = page.querySelector('.bouton-compte .badge');

    expect(badge?.textContent).toContain('2');
    expect(badge?.textContent).toContain('notifications non lues');
    // Rappel visuel sur le bouton du compte, sans doublon pour les lecteurs d'écran
    expect(badgeBouton?.textContent?.trim()).toBe('2');
    expect(badgeBouton?.getAttribute('aria-hidden')).toBe('true');
  });

  it('propose Mes messages avec le nombre de messages non lus, additionné sur le bouton du compte', async () => {
    session.connecte.set(true);
    compteur.nonLues.set(2);
    compteur.messagesNonLus.set(1);
    const page = await afficher();
    const lien = page.querySelector('a[href="/messages"]');

    expect(lien?.textContent).toContain('Mes messages');
    expect(lien?.querySelector('.badge')?.textContent).toContain('1');
    expect(lien?.querySelector('.badge')?.textContent).toContain('message non lu');
    expect(page.querySelector('.bouton-compte .badge')?.textContent?.trim()).toBe('3');
  });

  it('n’affiche pas de badge sans notification non lue', async () => {
    session.connecte.set(true);

    expect((await afficher()).querySelector('.badge')).toBeNull();
  });

  it('ouvre et ferme le menu des petits écrans, et le referme après un changement de page', async () => {
    const fixture = TestBed.createComponent(Entete);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;
    const bouton = page.querySelector<HTMLButtonElement>('.bouton-menu')!;
    const menu = page.querySelector('#menu-principal')!;

    expect(bouton.getAttribute('aria-controls')).toBe('menu-principal');
    expect(bouton.getAttribute('aria-expanded')).toBe('false');
    expect(bouton.textContent).toContain('Ouvrir le menu');

    bouton.click();
    await fixture.whenStable();
    expect(bouton.getAttribute('aria-expanded')).toBe('true');
    expect(bouton.textContent).toContain('Fermer le menu');
    expect(menu.classList).toContain('ouvert');

    await TestBed.inject(Router).navigateByUrl('/boutique');
    await fixture.whenStable();
    expect(bouton.getAttribute('aria-expanded')).toBe('false');
    expect(menu.classList).not.toContain('ouvert');
  });

  it('regroupe les liens personnels dans le menu du compte, refermé par Échap, un clic extérieur ou un changement de page', async () => {
    session.connecte.set(true);
    const fixture = TestBed.createComponent(Entete);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;
    const bouton = page.querySelector<HTMLButtonElement>('.bouton-compte')!;
    const panneau = page.querySelector('#panneau-compte')!;
    // jsdom (fenêtre de 1024 px) applique le style petit écran qui masque ce bouton et refuse de lui donner
    // le focus : on vérifie donc l'appel à focus()
    const focus = vi.spyOn(bouton, 'focus');
    const ouvrir = async () => {
      bouton.click();
      await fixture.whenStable();
    };

    expect(bouton.textContent).toContain('Menu du compte de');
    expect(bouton.textContent).toContain('lucie');
    expect(bouton.getAttribute('aria-controls')).toBe('panneau-compte');
    expect(bouton.getAttribute('aria-expanded')).toBe('false');
    expect(panneau.classList).not.toContain('ouvert');

    await ouvrir();
    expect(bouton.getAttribute('aria-expanded')).toBe('true');
    expect(panneau.classList).toContain('ouvert');
    // Un clic dans le panneau ne le referme pas
    panneau.querySelector<HTMLElement>('.bonjour')!.click();
    await fixture.whenStable();
    expect(panneau.classList).toContain('ouvert');

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    await fixture.whenStable();
    expect(panneau.classList).not.toContain('ouvert');
    expect(focus).toHaveBeenCalled();

    await ouvrir();
    document.body.click();
    await fixture.whenStable();
    expect(panneau.classList).not.toContain('ouvert');

    await ouvrir();
    await TestBed.inject(Router).navigateByUrl('/boutique');
    await fixture.whenStable();
    expect(panneau.classList).not.toContain('ouvert');
  });

  it('Échap sans menu du compte ouvert ne déplace pas le focus', async () => {
    session.connecte.set(true);
    const page = await afficher();
    const focus = vi.spyOn(page.querySelector<HTMLButtonElement>('.bouton-compte')!, 'focus');

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));

    expect(focus).not.toHaveBeenCalled();
  });
});
