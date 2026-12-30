import { Routes } from '@angular/router';
import { autoLoginPartialRoutesGuard } from 'angular-auth-oidc-client';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: "La Petite Maison de l'Épouvante : le lieu de rêve pour frissonner",
    // Public : présentation de la maison, nouveautés et derniers articles
    loadComponent: () => import('./features/accueil/accueil').then((m) => m.Accueil),
  },
  {
    path: 'articles',
    title: "Le journal | La Petite Maison de l'Épouvante",
    // Public : news et articles de fond accessibles à tout internaute (US14)
    loadComponent: () =>
      import('./features/articles/liste/articles-liste').then((m) => m.ArticlesListe),
  },
  {
    path: 'articles/:slug',
    // Titre de l'onglet fixé par le composant, d'après l'article
    loadComponent: () =>
      import('./features/articles/detail/article-detail').then((m) => m.ArticleDetail),
  },
  {
    path: 'annonces',
    title: "Annonces | La Petite Maison de l'Épouvante",
    // Public : consultable sans compte (US1)
    loadComponent: () => import('./features/annonces/liste/annonces').then((m) => m.Annonces),
  },
  {
    path: 'annonces/:id',
    title: "Annonce | La Petite Maison de l'Épouvante",
    loadComponent: () =>
      import('./features/annonces/detail/annonce-detail').then((m) => m.AnnonceDetail),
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
  {
    path: 'boutique',
    title: "Boutique | La Petite Maison de l'Épouvante",
    // Public : consultable sans compte (US6)
    loadComponent: () => import('./features/boutique/liste/boutique').then((m) => m.Boutique),
  },
  {
    path: 'boutique/:id',
    title: "Produit | La Petite Maison de l'Épouvante",
    // Public ; commander demande d'être connecté (US8)
    loadComponent: () =>
      import('./features/boutique/detail/produit-detail').then((m) => m.ProduitDetail),
  },
  {
    path: 'paiement/:id',
    title: "Paiement | La Petite Maison de l'Épouvante",
    // Paiement d'une commande : réservé aux membres connectés (US8)
    canActivate: [autoLoginPartialRoutesGuard],
    loadComponent: () => import('./features/paiement/paiement').then((m) => m.Paiement),
  },
  {
    path: 'mon-compte',
    title: "Mon compte | La Petite Maison de l'Épouvante",
    // Profil et sécurité du compte, dans le site (US11)
    canActivate: [autoLoginPartialRoutesGuard],
    loadComponent: () => import('./features/mon-compte/mon-compte').then((m) => m.MonCompte),
  },
  {
    path: 'messages',
    title: "Mes messages | La Petite Maison de l'Épouvante",
    // Conversations avec les autres membres au sujet des annonces (US15)
    canActivate: [autoLoginPartialRoutesGuard],
    loadComponent: () => import('./features/messages/messages').then((m) => m.Messages),
  },
  {
    path: 'mes-commandes',
    title: "Mes commandes | La Petite Maison de l'Épouvante",
    canActivate: [autoLoginPartialRoutesGuard],
    loadComponent: () =>
      import('./features/mes-commandes/mes-commandes').then((m) => m.MesCommandes),
  },
  {
    path: 'gestion-boutique',
    title: "Gestion de la boutique | La Petite Maison de l'Épouvante",
    // Connexion exigée ; le rôle GESTIONNAIRE est vérifié par le service catalogue (US7)
    canActivate: [autoLoginPartialRoutesGuard],
    loadComponent: () =>
      import('./features/gestion-boutique/gestion-boutique').then((m) => m.GestionBoutique),
  },
  { path: '**', redirectTo: '' },
];
