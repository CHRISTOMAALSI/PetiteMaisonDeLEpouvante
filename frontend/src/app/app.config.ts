import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import localeFr from '@angular/common/locales/fr';
import { ApplicationConfig, LOCALE_ID, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withComponentInputBinding, withViewTransitions } from '@angular/router';
import {
  authInterceptor,
  LogLevel,
  provideAuth,
  withAppInitializerAuthCheck,
} from 'angular-auth-oidc-client';

import { routes } from './app.routes';
import { APP_CONFIG, AppConfig } from './core/config/app-config';

registerLocaleData(localeFr);

export function creerAppConfig(config: AppConfig): ApplicationConfig {
  const origine = window.location.origin;

  return {
    providers: [
      provideBrowserGlobalErrorListeners(),
      // Fondu enchaîné entre les pages (sans effet dans les navigateurs qui ne gèrent pas l'API)
      provideRouter(
        routes,
        withComponentInputBinding(),
        withViewTransitions({ skipInitialTransition: true }),
      ),
      { provide: APP_CONFIG, useValue: config },
      // Dates et nombres au format français
      { provide: LOCALE_ID, useValue: 'fr-FR' },

      // Connexion OpenID Connect (Authorization Code + PKCE) avec Keycloak. Librairie générique :
      // changer de fournisseur d'identité ne demande que de modifier config.json.
      provideAuth(
        {
          config: {
            authority: config.oidc.authority,
            clientId: config.oidc.clientId,
            redirectUrl: `${origine}/`,
            postLogoutRedirectUri: `${origine}/`,
            responseType: 'code',
            // Pas de « offline_access » : pas de jeton de longue durée stocké dans le navigateur
            scope: 'openid profile',
            // Renouvellement automatique du jeton (durée de vie : 5 min) avant son expiration
            silentRenew: true,
            useRefreshToken: true,
            renewTimeBeforeTokenExpiresInSeconds: 30,
            ignoreNonceAfterRefresh: true,
            // Le jeton n'est ajouté QU'AUX appels vers notre API, jamais vers un autre site
            secureRoutes: [config.apiUrl],
            logLevel: LogLevel.Warn,
          },
        },
        // Au démarrage : traite le retour de Keycloak ou restaure la session existante
        withAppInitializerAuthCheck(),
      ),
      provideHttpClient(withInterceptors([authInterceptor()])),
    ],
  };
}
