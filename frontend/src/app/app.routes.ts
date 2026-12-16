import { Routes } from '@angular/router';
import { autoLoginPartialRoutesGuard } from 'angular-auth-oidc-client';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'annonces' },
  {
    path: 'annonces',
    title: "Annonces | La Petite Maison de l'Épouvante",
    // Public : consultable sans compte (US1)
    loadComponent: () => import('./features/annonces/liste/annonces').then((m) => m.Annonces),
  },
  {
    path: 'annonces/:id',
    title: "Annonce | La Petite Maison de l'Épouvante",
    loadComponent: () => import('./features/annonces/detail/annonce-detail').then((m) => m.AnnonceDetail),
  },
  {
    path: 'publier',
    title: "Publier une annonce | La Petite Maison de l'Épouvante",
    // Non connecté : redirection automatique vers la page de connexion Keycloak (US2)
    canActivate: [autoLoginPartialRoutesGuard],
    loadComponent: () => import('./features/publier/publier').then((m) => m.Publier),
  },
  {
    path: 'mon-espace',
    title: "Mon espace | La Petite Maison de l'Épouvante",
    canActivate: [autoLoginPartialRoutesGuard],
    loadComponent: () => import('./features/mon-espace/mon-espace').then((m) => m.MonEspace),
  },
  { path: '**', redirectTo: 'annonces' },
];
