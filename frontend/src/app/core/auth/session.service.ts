import { computed, inject, Injectable } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router } from '@angular/router';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { filter, map, of, switchMap, take } from 'rxjs';

/**
 * Actions de compte exécutées par Keycloak (« application initiated actions ») : le membre quitte le site
 * le temps d'un formulaire aux couleurs du site, puis revient.
 */
export type ActionCompte = 'UPDATE_PROFILE' | 'UPDATE_PASSWORD' | 'delete_account';

/** Page où revenir après un passage par Keycloak (qui renvoie toujours à l'accueil) */
const CLE_RETOUR = 'petitemaison.retour-apres-action';

/** Profil du membre, lu dans les informations d'identité fournies par Keycloak */
export interface Profil {
  pseudo: string;
  email: string | null;
  emailVerifie: boolean;
  prenom: string | null;
  nom: string | null;
}

/**
 * État de connexion exposé sous forme de signaux, pour les composants.
 * Les rôles servent uniquement à l'affichage (bouton « Retirer », gestion de la boutique) : c'est le serveur
 * qui vérifie réellement les droits à chaque requête.
 */
@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly oidc = inject(OidcSecurityService);
  private readonly router = inject(Router);

  readonly connecte = toSignal(this.oidc.isAuthenticated$.pipe(map((r) => r.isAuthenticated)), {
    initialValue: false,
  });

  private readonly utilisateur = toSignal(this.oidc.userData$.pipe(map((r) => r.userData)), {
    initialValue: null,
  });

  /** Rôles du realm, lus dans le jeton d'accès (claim realm_access.roles) */
  readonly roles = toSignal(
    this.oidc.isAuthenticated$.pipe(
      switchMap((r) => (r.isAuthenticated ? this.oidc.getPayloadFromAccessToken() : of(null))),
      map((jeton) => (jeton?.realm_access?.roles as string[] | undefined) ?? []),
    ),
    { initialValue: [] as string[] },
  );

  readonly pseudo = computed(
    () => (this.utilisateur()?.preferred_username as string | undefined) ?? '',
  );

  readonly profil = computed<Profil>(() => {
    const u = (this.utilisateur() ?? {}) as Record<string, unknown>;
    const texte = (cle: string) =>
      typeof u[cle] === 'string' && u[cle] ? (u[cle] as string) : null;
    return {
      pseudo: this.pseudo(),
      email: texte('email'),
      emailVerifie: u['email_verified'] === true,
      prenom: texte('given_name'),
      nom: texte('family_name'),
    };
  });

  readonly estModerateur = computed(() => this.roles().includes('MODERATEUR'));

  readonly estGestionnaire = computed(() => this.roles().includes('GESTIONNAIRE'));

  /** Connexion ; avec une page de retour, le membre y revient ensuite au lieu de l'accueil */
  seConnecter(retour?: string): void {
    if (retour) {
      sessionStorage.setItem(CLE_RETOUR, retour);
    }
    this.oidc.authorize();
  }

  seDeconnecter(): void {
    this.oidc.logoff().subscribe();
  }

  /**
   * Lance une action de compte dans Keycloak (paramètre kc_action). Après la modification du profil ou du
   * mot de passe, le membre revient sur « Mon compte » ; après la suppression, sur l'accueil.
   */
  agirSurLeCompte(action: ActionCompte): void {
    if (action !== 'delete_account') {
      sessionStorage.setItem(CLE_RETOUR, '/mon-compte');
    }
    this.oidc.authorize(undefined, { customParams: { kc_action: action } });
  }

  /** Au retour de Keycloak, une fois la première page affichée, rouvre la page d'où le membre est parti */
  reprendreApresKeycloak(): void {
    const retour = sessionStorage.getItem(CLE_RETOUR);
    if (!retour) {
      return;
    }
    sessionStorage.removeItem(CLE_RETOUR);
    this.router.events
      .pipe(
        filter((e) => e instanceof NavigationEnd),
        take(1),
      )
      .subscribe(() => this.router.navigateByUrl(retour));
  }
}
