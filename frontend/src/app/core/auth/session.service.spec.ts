import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { BehaviorSubject, of } from 'rxjs';

import { SessionService } from './session.service';

describe('SessionService', () => {
  const authentification = new BehaviorSubject({ isAuthenticated: false });
  const utilisateur = new BehaviorSubject<{ userData: unknown }>({ userData: null });
  const oidc = {
    isAuthenticated$: authentification,
    userData$: utilisateur,
    getPayloadFromAccessToken: vi.fn(),
    authorize: vi.fn(),
    logoff: vi.fn(() => of(null)),
  };

  beforeEach(() => {
    authentification.next({ isAuthenticated: false });
    utilisateur.next({ userData: null });
    vi.clearAllMocks();
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: '', children: [] },
          { path: 'mon-compte', children: [] },
        ]),
        { provide: OidcSecurityService, useValue: oidc },
      ],
    });
  });

  it('considère un visiteur comme non connecté et sans rôle', () => {
    const session = TestBed.inject(SessionService);

    expect(session.connecte()).toBe(false);
    expect(session.pseudo()).toBe('');
    expect(session.estModerateur()).toBe(false);
    expect(session.estGestionnaire()).toBe(false);
  });

  it('expose le pseudo et reconnaît un modérateur grâce aux rôles du jeton d’accès', () => {
    oidc.getPayloadFromAccessToken.mockReturnValue(
      of({ realm_access: { roles: ['MEMBRE', 'MODERATEUR'] } }),
    );
    const session = TestBed.inject(SessionService);

    authentification.next({ isAuthenticated: true });
    utilisateur.next({ userData: { preferred_username: 'moderateur' } });

    expect(session.connecte()).toBe(true);
    expect(session.pseudo()).toBe('moderateur');
    expect(session.estModerateur()).toBe(true);
  });

  it('reconnaît un gestionnaire de la boutique grâce aux rôles du jeton d’accès', () => {
    oidc.getPayloadFromAccessToken.mockReturnValue(
      of({ realm_access: { roles: ['MEMBRE', 'GESTIONNAIRE'] } }),
    );
    const session = TestBed.inject(SessionService);

    authentification.next({ isAuthenticated: true });

    expect(session.estGestionnaire()).toBe(true);
    expect(session.estModerateur()).toBe(false);
  });

  it('ne donne pas le rôle de modérateur à un simple membre', () => {
    oidc.getPayloadFromAccessToken.mockReturnValue(of({ realm_access: { roles: ['MEMBRE'] } }));
    const session = TestBed.inject(SessionService);

    authentification.next({ isAuthenticated: true });

    expect(session.estModerateur()).toBe(false);
  });

  it('délègue la connexion et la déconnexion à Keycloak', () => {
    const session = TestBed.inject(SessionService);

    session.seConnecter();
    session.seDeconnecter();

    expect(oidc.authorize).toHaveBeenCalled();
    expect(oidc.logoff).toHaveBeenCalled();
    expect(sessionStorage.getItem('petitemaison.retour-apres-action')).toBeNull();
  });

  it('retient la page où revenir après une connexion demandée depuis une page précise', () => {
    TestBed.inject(SessionService).seConnecter('/annonces/a1');

    expect(oidc.authorize).toHaveBeenCalled();
    expect(sessionStorage.getItem('petitemaison.retour-apres-action')).toBe('/annonces/a1');
  });

  it('expose le profil du membre, lu dans ses informations d’identité', () => {
    const session = TestBed.inject(SessionService);

    expect(session.profil()).toEqual({
      pseudo: '',
      email: null,
      emailVerifie: false,
      prenom: null,
      nom: null,
    });

    utilisateur.next({
      userData: {
        preferred_username: 'lucie',
        email: 'lucie@exemple.fr',
        email_verified: true,
        given_name: 'Lucie',
        family_name: '',
      },
    });

    expect(session.profil()).toEqual({
      pseudo: 'lucie',
      email: 'lucie@exemple.fr',
      emailVerifie: true,
      prenom: 'Lucie',
      nom: null,
    });
  });

  it('lance une action de compte dans Keycloak et retient la page où revenir', () => {
    const session = TestBed.inject(SessionService);

    session.agirSurLeCompte('UPDATE_PASSWORD');

    expect(oidc.authorize).toHaveBeenCalledWith(undefined, {
      customParams: { kc_action: 'UPDATE_PASSWORD' },
    });
    expect(sessionStorage.getItem('petitemaison.retour-apres-action')).toBe('/mon-compte');
  });

  it('ne revient pas sur Mon compte après la suppression du compte', () => {
    TestBed.inject(SessionService).agirSurLeCompte('delete_account');

    expect(oidc.authorize).toHaveBeenCalledWith(undefined, {
      customParams: { kc_action: 'delete_account' },
    });
    expect(sessionStorage.getItem('petitemaison.retour-apres-action')).toBeNull();
  });

  it('rouvre Mon compte au retour de Keycloak, une seule fois, après la première page affichée', async () => {
    sessionStorage.setItem('petitemaison.retour-apres-action', '/mon-compte');
    const session = TestBed.inject(SessionService);
    const router = TestBed.inject(Router);

    session.reprendreApresKeycloak();
    expect(sessionStorage.getItem('petitemaison.retour-apres-action')).toBeNull();
    await router.navigateByUrl('/');
    await new Promise((r) => setTimeout(r));

    expect(router.url).toBe('/mon-compte');
  });

  it('ne fait rien au démarrage sans action de compte en cours', async () => {
    const session = TestBed.inject(SessionService);
    const router = TestBed.inject(Router);

    session.reprendreApresKeycloak();
    await router.navigateByUrl('/');

    expect(router.url).toBe('/');
  });
});
