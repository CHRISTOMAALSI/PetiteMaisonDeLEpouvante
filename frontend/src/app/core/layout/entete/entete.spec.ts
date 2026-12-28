import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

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
  const compteur = { nonLues: signal(0) };

  beforeEach(() => {
    session.connecte.set(false);
    session.estModerateur.set(false);
    session.estGestionnaire.set(false);
    compteur.nonLues.set(0);
    vi.clearAllMocks();
    TestBed.configureTestingModule({
      imports: [Entete],
      providers: [
        provideRouter([]),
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

  it('propose seulement les annonces, la boutique et la connexion à un visiteur', async () => {
    const page = await afficher();

    expect(page.textContent).toContain('Annonces');
    expect(page.querySelector('a[href="/boutique"]')?.textContent).toContain('Boutique');
    expect(page.textContent).not.toContain('Publier');
    expect(page.textContent).not.toContain('Mon espace');
    expect(page.textContent).not.toContain('Mes commandes');
    page.querySelector('button')?.click();
    expect(session.seConnecter).toHaveBeenCalled();
  });

  it('affiche le pseudo, les liens membres et la déconnexion à un membre connecté', async () => {
    session.connecte.set(true);
    const page = await afficher();

    expect(page.textContent).toContain('Bonjour lucie');
    expect(page.textContent).toContain('Publier');
    expect(page.textContent).toContain('Mon espace');
    expect(page.querySelector('a[href="/mes-commandes"]')?.textContent).toContain('Mes commandes');
    expect(page.textContent).not.toContain('modérateur');
    expect(page.querySelector('a[href="/gestion-boutique"]')).toBeNull();
    page.querySelector('button')?.click();
    expect(session.seDeconnecter).toHaveBeenCalled();
  });

  it('propose un lien vers la console de compte Keycloak à un membre connecté', async () => {
    session.connecte.set(true);
    const lien = (await afficher()).querySelector<HTMLAnchorElement>('a.lien-compte');

    expect(lien?.textContent).toContain('Mon compte');
    expect(lien?.getAttribute('href')).toMatch(/^http:\/\/idp\/account\?referrer=front&referrer_uri=/);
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

    expect((await afficher()).querySelector('a[href="/gestion-boutique"]')?.textContent).toContain('Gestion');
  });

  it('affiche le nombre de notifications non lues, avec un texte pour les lecteurs d’écran', async () => {
    session.connecte.set(true);
    compteur.nonLues.set(2);
    const badge = (await afficher()).querySelector('.badge');

    expect(badge?.textContent).toContain('2');
    expect(badge?.textContent).toContain('notifications non lues');
  });

  it('n’affiche pas de badge sans notification non lue', async () => {
    session.connecte.set(true);

    expect((await afficher()).querySelector('.badge')).toBeNull();
  });
});
