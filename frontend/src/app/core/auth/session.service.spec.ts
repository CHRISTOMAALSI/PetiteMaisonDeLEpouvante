import { TestBed } from '@angular/core/testing';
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
    TestBed.configureTestingModule({ providers: [{ provide: OidcSecurityService, useValue: oidc }] });
  });

  it('considère un visiteur comme non connecté et sans rôle', () => {
    const session = TestBed.inject(SessionService);

    expect(session.connecte()).toBe(false);
    expect(session.pseudo()).toBe('');
    expect(session.estModerateur()).toBe(false);
    expect(session.estGestionnaire()).toBe(false);
  });

  it('expose le pseudo et reconnaît un modérateur grâce aux rôles du jeton d’accès', () => {
    oidc.getPayloadFromAccessToken.mockReturnValue(of({ realm_access: { roles: ['MEMBRE', 'MODERATEUR'] } }));
    const session = TestBed.inject(SessionService);

    authentification.next({ isAuthenticated: true });
    utilisateur.next({ userData: { preferred_username: 'moderateur' } });

    expect(session.connecte()).toBe(true);
    expect(session.pseudo()).toBe('moderateur');
    expect(session.estModerateur()).toBe(true);
  });

  it('reconnaît un gestionnaire de la boutique grâce aux rôles du jeton d’accès', () => {
    oidc.getPayloadFromAccessToken.mockReturnValue(of({ realm_access: { roles: ['MEMBRE', 'GESTIONNAIRE'] } }));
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
  });
});
