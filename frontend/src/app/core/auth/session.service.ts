import { computed, inject, Injectable } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { map, of, switchMap } from 'rxjs';

/**
 * État de connexion exposé sous forme de signaux, pour les composants.
 * Les rôles servent uniquement à l'affichage (bouton « Retirer », gestion de la boutique) : c'est le serveur
 * qui vérifie réellement les droits à chaque requête.
 */
@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly oidc = inject(OidcSecurityService);

  readonly connecte = toSignal(this.oidc.isAuthenticated$.pipe(map((r) => r.isAuthenticated)), {
    initialValue: false,
  });

  private readonly utilisateur = toSignal(this.oidc.userData$.pipe(map((r) => r.userData)), {
    initialValue: null,
  });

  /** Rôles du realm, lus dans le jeton d'accès (claim realm_access.roles) */
  private readonly roles = toSignal(
    this.oidc.isAuthenticated$.pipe(
      switchMap((r) => (r.isAuthenticated ? this.oidc.getPayloadFromAccessToken() : of(null))),
      map((jeton) => (jeton?.realm_access?.roles as string[] | undefined) ?? []),
    ),
    { initialValue: [] as string[] },
  );

  readonly pseudo = computed(() => (this.utilisateur()?.preferred_username as string | undefined) ?? '');

  readonly estModerateur = computed(() => this.roles().includes('MODERATEUR'));

  readonly estGestionnaire = computed(() => this.roles().includes('GESTIONNAIRE'));

  seConnecter(): void {
    this.oidc.authorize();
  }

  seDeconnecter(): void {
    this.oidc.logoff().subscribe();
  }
}
