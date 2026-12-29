# Exigences et backlog

## 1. Exigences de la plateforme

### Exigences fonctionnelles

Les besoins exprimés par La Petite Maison de l'Épouvante sont regroupés en épopées : de grands blocs fonctionnels, découpés en user stories au moment de leur réalisation.

| Épopée | Besoin | Version |
| --- | --- | --- |
| **E1. Boutique en ligne** | Vente des produits disponibles en magasin (figurines, jeux, Blu-ray…) et des figurines exclusives Evil Ed · panier · paiement · suivi et historique des commandes | V1 |
| **E2. Fanzine numérique** | Achat de numéros numérisés · lecture dans une liseuse intégrée à l'espace membre · abonnement papier ou numérique et renouvellement | V1 |
| **E3. Recommandations** | Suggestion de produits à partir des recherches et des achats de l'utilisateur | V1 |
| **E4. Espace communautaire** | Annonces d'échange ou de don entre particuliers · liste des objets recherchés · notifications selon les centres d'intérêt, puis selon la navigation · modération · chat entre passionnés | V1 |
| **E5. Espace membre** | Compte · réglage des notifications et des recommandations · accès aux achats, aux annonces et au fanzine | V1 |
| **E6. Contenus éditoriaux** | News et articles de fond accessibles à tout internaute | V1 |
| **E7. Enchères et diffusion Evil Ed** | Système d'enchères · diffusion des productions du collectif Evil Ed | V2 |
| **E8. Festival en ligne** | Diffusion des films du festival en séances limitées (nombre de places, horaires fixes) | V3 |

### Exigences non fonctionnelles

| Exigence | Formulation | Suivi |
| --- | --- | --- |
| **Sécurité** | Plateforme commerciale : authentification centralisée, contrôle des droits dans chaque service, communications chiffrées (HTTPS), aucune vulnérabilité critique ou haute en production | Indicateur I3 |
| **Accessibilité** | Interface conforme au RGAA (Référentiel général d'amélioration de l'accessibilité) | Audit d'accessibilité, relais accessibilité |
| **Hébergement** | Hébergement en Europe. Cible de production : un fournisseur cloud européen proposant Kubernetes managé (OVHcloud, Scaleway). Le prototype est déployé sur Minikube | Choix d'hébergement |
| **Données personnelles** | Conformité au RGPD : seules les données nécessaires sont collectées (pseudo, centres d'intérêt), l'identifiant interne d'un membre n'est jamais exposé publiquement | Revue de code |
| **Performance** | Interface fluide, y compris lors des pics d'affluence (festival, sortie d'un numéro, mise en vente d'une figurine exclusive) | Indicateur I4 |
| **Maintenabilité** | Code évolutif pour accueillir la V2 et la V3 | Indicateurs I1 et I2 |

## 2. Périmètre du prototype

Le prototype n'a pas vocation à couvrir l'ensemble des épopées. Il sert de **support** pour mettre en œuvre et démontrer toute la chaîne exigée : architecture distribuée, sécurité, CI/CD, déploiement sur un orchestrateur, observabilité et montée en charge. Il est réalisé en deux incréments.

| Incrément | Fonctionnalité | Services | Statut |
| --- | --- | --- | --- |
| **1** | **Troc et notifications** (épopée E4) : un membre publie une annonce, les membres intéressés par sa catégorie sont notifiés | `troc`, `notifications` | **Réalisé** |
| 2 | **Vente** (épopée E1) : catalogue, commande, réservation du stock, mise en vente d'une figurine exclusive en quantité limitée | `catalogue`, `commandes` | **En cours** : conception validée le 28/12/2026 (section 5) |

L'incrément 1 couvre à lui seul toutes les exigences techniques de la mission. Il est le plus simple des deux (pas de paiement, pas de gestion de stock) : il permet de mettre en place la plateforme complète sans cumuler les difficultés. L'incrément 2 s'appuie ensuite sur une chaîne déjà opérationnelle.

### Correspondance avec les exigences de la mission

| Exigence de la mission | Démontrée par (incrément 1) |
| --- | --- |
| Une fonctionnalité métier décrite par un backlog | US1 à US5 |
| Authentification et autorisation | Visiteur anonyme (US1), membre connecté (US2, US4, US5), modérateur (US3) |
| Architecture distribuée | Deux services, une gateway, communication par événements Kafka (US2 → US5) |
| Tests d'acceptation | Un test automatisé par critère d'acceptation |
| Test de charge | Consultation des annonces (US1) et publication (US2) |

## 3. Le domaine du prototype

### Rôles

| Rôle | Qui | Droits |
| --- | --- | --- |
| **Visiteur** | Internaute non connecté | Consulter les annonces publiées et le catalogue de la boutique |
| **Membre** (`MEMBRE`) | Utilisateur inscrit et connecté | Publier des annonces, choisir ses centres d'intérêt, consulter ses notifications, commander dans la boutique |
| **Modérateur** (`MODERATEUR`) | Membre de l'équipe de la Petite Maison | Droits du membre + retirer une annonce non conforme |
| **Gestionnaire** (`GESTIONNAIRE`, incrément 2) | Membre de l'équipe chargé de la boutique | Droits du membre + ajouter un produit, son image et régler son stock |

Les rôles sont attribués dans Keycloak et transmis dans le jeton JWT.

### Annonce

Une annonce est un objet qu'un **particulier** propose à la communauté, en échange ou en don. Ce n'est pas un produit vendu par la boutique : il n'y a ni prix ni paiement.

| Champ | Description | Règle |
| --- | --- | --- |
| Titre | Nom de l'objet | Obligatoire, 5 à 100 caractères |
| Description | État, détails | Obligatoire, 10 à 2 000 caractères |
| Catégorie | Voir la liste ci-dessous | Obligatoire, valeur de la liste |
| Type | `ECHANGE` ou `DON` | Obligatoire |
| Recherché en échange | Ce que l'auteur souhaite recevoir | Facultatif, 200 caractères au maximum, uniquement pour un échange |
| Auteur | Pseudo public du membre | Issu du jeton, jamais saisi |
| Date de publication | | Fixée par le serveur |
| Statut | `PUBLIEE`, `RETIREE` (par la modération) ou `CLOTUREE` (par l'auteur, US12) | `PUBLIEE` à la création. Seule une annonce publiée peut être retirée ou clôturée |
| Photo | Photo de l'objet (US13) | Facultative. JPEG, PNG ou WebP, 5 Mo au maximum, réencodée et sans métadonnées (ADR 003). Servie uniquement tant que l'annonce est publiée |

**Catégories** : `FIGURINES`, `FILMS` (DVD, Blu-ray), `BANDES_DESSINEES`, `JEUX_DE_SOCIETE`, `GOODIES`, `FANZINES`.

**Règle d'échange par la plateforme** : le titre, la description et le champ « recherché en échange » ne peuvent contenir ni adresse email, ni numéro de téléphone, ni lien. Les échanges entre membres doivent passer par la plateforme, ce qui protège les membres (démarchage, arnaques) et permet la modération.

### Événement `AnnoncePubliee`

Publié par le service `troc` sur le topic Kafka `troc.annonces` à chaque nouvelle annonce, consommé par le service `notifications`.

| Champ | Description |
| --- | --- |
| `evenementId` | Identifiant unique de l'événement (permet d'ignorer un doublon) |
| `annonceId` | Identifiant de l'annonce |
| `titre` | Titre de l'annonce |
| `categorie` | Catégorie de l'annonce |
| `type` | `ECHANGE` ou `DON` |
| `auteurId` | Identifiant interne de l'auteur (pour ne pas le notifier de sa propre annonce). Circule uniquement entre services, jamais exposé publiquement |
| `date` | Date de publication |

## 4. Backlog de l'incrément 1

Les critères d'acceptation sont rédigés au format *Étant donné / Quand / Alors*. **Chacun fait l'objet d'un test d'acceptation automatisé**, exécuté à chaque pull request (indicateur I2).

### US1 : consulter les annonces

> **En tant que** visiteur, **je veux** consulter les annonces de troc et de don, **afin de** découvrir les objets proposés par la communauté.

Service : `troc` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA1.1 | **Étant donné** des annonces publiées, **quand** un visiteur non connecté consulte la liste, **alors** il obtient les annonces publiées, de la plus récente à la plus ancienne, par pages de 20 (50 au maximum) |
| CA1.2 | **Étant donné** des annonces de plusieurs catégories, **quand** le visiteur filtre sur une catégorie, **alors** seules les annonces de cette catégorie sont renvoyées |
| CA1.3 | **Étant donné** une annonce retirée par la modération, **quand** le visiteur consulte la liste ou le détail, **alors** cette annonce n'apparaît pas (le détail renvoie 404) |
| CA1.4 | **Étant donné** une annonce publiée, **quand** le visiteur la consulte, **alors** il voit le pseudo de l'auteur, mais jamais son identifiant interne |

### US2 : publier une annonce

> **En tant que** membre, **je veux** publier une annonce d'échange ou de don, **afin de** proposer un objet aux autres passionnés.

Service : `troc` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA2.1 | **Étant donné** un membre connecté, **quand** il publie une annonce valide, **alors** l'annonce est créée avec le statut `PUBLIEE`, son pseudo comme auteur, et elle apparaît dans la liste (US1) |
| CA2.2 | **Étant donné** un visiteur non connecté, **quand** il tente de publier, **alors** la demande est refusée (401) |
| CA2.3 | **Étant donné** un membre connecté, **quand** il publie une annonce dont un champ est absent ou hors des limites, **alors** la demande est refusée (400) avec un message par champ en erreur |
| CA2.4 | **Étant donné** un membre connecté, **quand** le titre, la description ou le champ « recherché en échange » contient un email, un numéro de téléphone ou un lien, **alors** la demande est refusée (400) |
| CA2.5 | **Étant donné** une annonce publiée, **alors** un événement `AnnoncePubliee` est émis sur Kafka. **Si Kafka est indisponible**, l'événement est conservé et émis à son retour : aucun événement n'est perdu |

### US3 : retirer une annonce non conforme

> **En tant que** modérateur, **je veux** retirer une annonce non conforme en indiquant un motif, **afin de** garder l'espace communautaire sain.

Service : `troc` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA3.1 | **Étant donné** un modérateur connecté et une annonce publiée, **quand** il la retire avec un motif (10 à 500 caractères), **alors** l'annonce passe au statut `RETIREE`, et le motif, la date et le modérateur sont conservés (traçabilité) |
| CA3.2 | **Étant donné** un membre sans le rôle modérateur, **quand** il tente de retirer une annonce, **alors** la demande est refusée (403) |
| CA3.3 | **Étant donné** un modérateur, **quand** il tente de retirer une annonce inexistante ou déjà retirée, **alors** la demande est refusée (404) |
| CA3.4 | **Étant donné** un modérateur, **quand** il retire une annonce sans motif, **alors** la demande est refusée (400) |

### US4 : choisir ses centres d'intérêt

> **En tant que** membre, **je veux** choisir les catégories qui m'intéressent, **afin d'**être prévenu des annonces qui me concernent.

Service : `notifications` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA4.1 | **Étant donné** un membre connecté qui n'a encore rien choisi, **quand** il consulte ses centres d'intérêt, **alors** la liste est vide |
| CA4.2 | **Étant donné** un membre connecté, **quand** il enregistre une liste de catégories, **alors** cette liste remplace la précédente |
| CA4.3 | **Étant donné** un membre connecté, **quand** il enregistre une catégorie inconnue, **alors** la demande est refusée (400) et ses centres d'intérêt sont inchangés |
| CA4.4 | **Étant donné** deux membres, **quand** l'un d'eux consulte ou modifie ses centres d'intérêt, **alors** il n'agit que sur les siens : le membre est identifié par son jeton, jamais par un paramètre de la requête |
| CA4.5 | **Étant donné** un visiteur non connecté, **quand** il tente d'accéder aux centres d'intérêt, **alors** la demande est refusée (401) |

### US5 : être notifié des annonces qui m'intéressent

> **En tant que** membre, **je veux** recevoir une notification quand une annonce d'une catégorie qui m'intéresse est publiée, **afin de** ne pas manquer un objet que je recherche.

Service : `notifications` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA5.1 | **Étant donné** un membre A intéressé par `FIGURINES`, **quand** un membre B publie une annonce `FIGURINES`, **alors** A reçoit, en moins de 10 secondes, une notification non lue contenant le titre de l'annonce et un lien vers elle |
| CA5.2 | **Étant donné** un membre intéressé par `FIGURINES`, **quand** il publie lui-même une annonce `FIGURINES`, **alors** il ne reçoit pas de notification pour sa propre annonce |
| CA5.3 | **Étant donné** un membre qui n'est pas intéressé par `FIGURINES`, **quand** une annonce `FIGURINES` est publiée, **alors** il ne reçoit aucune notification |
| CA5.4 | **Étant donné** un membre connecté, **quand** il consulte ses notifications, **alors** il voit uniquement les siennes, de la plus récente à la plus ancienne, avec le nombre de non lues, et il peut marquer une notification comme lue |
| CA5.5 | **Étant donné** un événement `AnnoncePubliee` reçu deux fois, **alors** une seule notification est créée par membre concerné |
| CA5.6 | **Étant donné** un message Kafka invalide, **alors** il est journalisé puis ignoré, sans bloquer le traitement des messages suivants |

### US11 : gérer mon compte

> **En tant que** membre, **je veux** modifier mon profil, changer mon mot de passe et pouvoir supprimer mon compte, **afin de** garder la maîtrise de mes données (droit à l'effacement du RGPD).

Service : Keycloak, page « Mon compte » du front · Priorité : importante

La page « Mon compte » est dans le site. Les modifications passent par les formulaires de Keycloak (actions initiées par l'application, paramètre `kc_action`), aux couleurs du site grâce au thème `petitemaison` : le mot de passe n'est jamais saisi dans l'application, et la connexion reste conforme à OAuth 2.1 (pas de formulaire de connexion dans le front). Décidé le 29/12/2026.

| # | Critère d'acceptation |
| --- | --- |
| CA11.1 | **Étant donné** un membre connecté, **quand** il ouvre « Mon compte » depuis le menu de son compte, **alors** il voit dans le site son pseudo, son adresse e-mail (vérifiée ou non), son prénom, son nom et ses rôles. Un visiteur est envoyé vers la page de connexion |
| CA11.2 | **Étant donné** un membre sur « Mon compte », **quand** il modifie son profil ou change son mot de passe, **alors** le formulaire de Keycloak, aux couleurs du site, s'ouvre puis le ramène sur « Mon compte » à jour. Un lien lui montre ses sessions ouvertes et ses appareils connectés (console de compte Keycloak) |
| CA11.3 | **Étant donné** un membre qui demande la suppression de son compte, **quand** il confirme dans le site, s'authentifie à nouveau puis confirme dans Keycloak, **alors** son compte est supprimé et il est déconnecté |

Limite connue : la suppression efface le compte dans Keycloak, mais pas encore les données des services. Les centres d'intérêt et les notifications du membre restent en base sans être rattachés à un compte, et ses annonces gardent son pseudo. Il faudra une purge, par exemple en écoutant les événements de suppression de Keycloak.

### US12 : gérer mes annonces

> **En tant que** membre, **je veux** retrouver mes annonces et clôturer celles qui ont trouvé preneur, **afin que** la liste publique ne montre que des objets encore disponibles.

Service : `troc` · Priorité : importante

La clôture est distincte du retrait : le retrait est un acte de modération tracé (motif, date, modérateur), la clôture une décision de l'auteur. Rien n'est supprimé.

| # | Critère d'acceptation |
| --- | --- |
| CA12.1 | **Étant donné** un membre connecté, **quand** il consulte ses annonces, **alors** il voit toutes les siennes, quel que soit leur statut, les plus récentes d'abord, avec le motif d'un éventuel retrait, mais jamais l'identité du modérateur |
| CA12.2 | **Étant donné** l'auteur d'une annonce publiée, **quand** il la clôture, **alors** elle passe au statut `CLOTUREE` avec sa date de clôture, et n'apparaît plus dans la consultation publique (liste et détail) |
| CA12.3 | **Étant donné** une annonce publiée, **quand** un autre membre, même modérateur, tente de la clôturer, **alors** la demande est refusée (403) ; sans jeton, 401 |
| CA12.4 | **Étant donné** une annonce inexistante, déjà clôturée ou retirée, **quand** on tente de la clôturer, **alors** la demande est refusée (404) et une trace de retrait éventuelle reste intacte |

### Écrans (front Angular)

| Écran | Accès | User stories |
| --- | --- | --- |
| Annonces : liste filtrable par catégorie et détail, avec la photo | Tout le monde | US1, US13, et le bouton « Retirer » pour un modérateur (US3) |
| Publier une annonce, avec une photo facultative | Membre connecté | US2, US13 |
| Mon espace : mes centres d'intérêt, mes notifications et mes annonces (avec clôture) | Membre connecté | US4, US5, US12 |
| Mon compte : profil et rôles, modification du profil et du mot de passe, sessions, suppression du compte | Membre connecté | US11 |

La connexion passe par Keycloak (OpenID Connect, Authorization Code + PKCE), sur des pages aux couleurs du site (thème `petitemaison`).

## 5. Backlog de l'incrément 2 : la boutique

Objectif : vendre en ligne les produits des magasins et les **figurines exclusives Evil Ed**, vendues uniquement sur le site en quantité limitée. L'enjeu technique est de ne **jamais vendre un exemplaire de plus que le stock**, même quand des centaines de clients commandent en même temps.

Décisions de conception : [ADR 002](../decisions/002-saga-commande-choregraphiee.md) (saga de commande chorégraphiée) et [ADR 003](../decisions/003-images-en-base.md) (images stockées en base).

Choix de périmètre :

- **une commande porte sur un seul produit**, avec une quantité. Pas de panier : il multiplierait les cas de la saga (réservation partielle) sans rien apporter à la démonstration ;
- **le paiement est simulé et toujours accepté** : aucune donnée bancaire n'est saisie ni stockée ;
- pas de livraison ni de facturation dans le prototype.

### Produit (service `catalogue`)

| Champ | Description | Règle |
| --- | --- | --- |
| Nom | | Obligatoire, 3 à 100 caractères |
| Description | | Obligatoire, 10 à 2 000 caractères |
| Catégorie | Même liste que les annonces | Obligatoire, valeur de la liste |
| Prix | En centimes d'euro, pour éviter les arrondis | Obligatoire, de 1 centime à 10 000 € |
| Stock | Exemplaires disponibles à la vente | Entier, jamais négatif |
| Exclusif | Figurine Evil Ed vendue uniquement sur le site | Oui ou non |
| Limite par client | Quantité maximale qu'un client peut acheter, toutes commandes confondues | De 1 à 10. Typiquement 2 pour un produit exclusif |
| Image | Photo du produit | Facultative. JPEG, PNG ou WebP, 5 Mo au maximum, réencodée et sans métadonnées (ADR 003) |

### Commande (service `commandes`)

| Champ | Description | Règle |
| --- | --- | --- |
| Client | Identifiant du membre | Issu du jeton, jamais saisi |
| Produit et quantité | Ce que le client commande | Quantité de 1 à 10 |
| Statut | `EN_ATTENTE`, puis `CONFIRMEE` ou `REFUSEE` | `EN_ATTENTE` à la création |
| Nom, prix unitaire, montant | Fixés par le catalogue au moment de la réservation | Jamais envoyés par le client |
| Motif de refus | `RUPTURE`, `PRODUIT_INCONNU` ou `LIMITE_PAR_CLIENT` | Uniquement pour une commande refusée |

### Événements de la saga

| Événement | Topic | Émetteur → consommateur | Contenu |
| --- | --- | --- | --- |
| `CommandeCreee` | `commandes.commandes` | `commandes` → `catalogue` | Identifiants de l'événement, de la commande, du produit et du client, quantité, date |
| `StockReserve` | `catalogue.stock` | `catalogue` → `commandes` | Identifiants de l'événement et de la commande, nom et prix unitaire du produit, quantité, date |
| `StockRefuse` | `catalogue.stock` | `catalogue` → `commandes` | Identifiants de l'événement et de la commande, motif, date |

Tous sont publiés par une outbox, et chaque consommateur ignore un événement déjà traité.

### US6 : consulter le catalogue

> **En tant que** visiteur, **je veux** parcourir les produits de la boutique, **afin de** trouver ce que je souhaite acheter.

Service : `catalogue` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA6.1 | **Étant donné** des produits en base, **quand** un visiteur non connecté consulte le catalogue, **alors** il voit les produits par pages, avec leur nom, leur prix, leur catégorie, leur disponibilité et l'indication « exclusivité » le cas échéant |
| CA6.2 | **Étant donné** des produits de plusieurs catégories, **quand** il filtre par catégorie, **alors** il ne voit que les produits de cette catégorie. Une catégorie inconnue est refusée (400) |
| CA6.3 | **Étant donné** un produit, **quand** il consulte son détail, **alors** il voit sa description, son stock disponible et sa limite par client. Un produit inexistant renvoie 404 |
| CA6.4 | **Étant donné** un produit avec une image, **quand** le navigateur la demande, **alors** elle est servie avec son type et une mise en cache immuable. Un produit sans image renvoie 404 sur l'image, et le front affiche un visuel par défaut |

### US7 : gérer les produits et leur stock

> **En tant que** gestionnaire, **je veux** ajouter un produit, sa photo et régler son stock, **afin de** le mettre en vente.

Service : `catalogue` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA7.1 | **Étant donné** un gestionnaire connecté, **quand** il crée un produit valide, **alors** le produit est créé (201) et apparaît dans le catalogue |
| CA7.2 | **Étant donné** un gestionnaire, **quand** il envoie un produit invalide (prix nul ou trop élevé, stock négatif, limite par client hors de 1 à 10…), **alors** la demande est refusée (400) avec un message par champ en erreur |
| CA7.3 | **Étant donné** un produit, **quand** le gestionnaire règle son stock, **alors** le nouveau stock est enregistré. Un stock négatif est refusé (400) |
| CA7.4 | **Étant donné** un produit, **quand** le gestionnaire envoie une image JPEG, PNG ou WebP de 5 Mo au plus, **alors** elle est réencodée, débarrassée de ses métadonnées et remplace la précédente. Un autre type de fichier (y compris un fichier renommé en `.jpg`) est refusé (400), un fichier trop lourd aussi (413) |
| CA7.5 | **Étant donné** un membre sans le rôle gestionnaire, **quand** il tente de créer ou de modifier un produit, **alors** la demande est refusée (403) ; sans jeton, 401 |

### US8 : passer une commande

> **En tant que** membre, **je veux** commander un produit, **afin de** l'acheter en ligne.

Service : `commandes` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA8.1 | **Étant donné** un membre connecté, **quand** il commande un produit et une quantité, **alors** la commande est enregistrée au statut `EN_ATTENTE` (202), à son nom : le client est identifié par son jeton, jamais par un paramètre |
| CA8.2 | **Étant donné** un membre, **quand** il commande une quantité inférieure à 1 ou supérieure à 10, **alors** la demande est refusée (400) |
| CA8.3 | **Étant donné** un visiteur non connecté, **quand** il tente de commander, **alors** la demande est refusée (401) |
| CA8.4 | **Étant donné** une commande enregistrée, **alors** l'événement `CommandeCreee` est enregistré dans la même transaction (outbox) : il est publié même si Kafka était indisponible au moment de la commande |

### US9 : réserver le stock (saga)

> **En tant que** client, **je veux** que ma commande soit confirmée seulement si le produit est disponible, **afin de** ne jamais payer un produit qui n'existe plus.

Services : `catalogue`, `commandes` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA9.1 | **Étant donné** un produit en stock, **quand** une commande est créée, **alors** le stock diminue de la quantité commandée et la commande passe à `CONFIRMEE` en moins de 10 secondes, avec le nom, le prix unitaire et le montant fixés par le catalogue |
| CA9.2 | **Étant donné** un stock insuffisant, **quand** une commande est créée, **alors** elle passe à `REFUSEE` avec le motif `RUPTURE`, et le stock est inchangé |
| CA9.3 | **Étant donné** un produit inexistant, **quand** une commande le vise, **alors** elle passe à `REFUSEE` avec le motif `PRODUIT_INCONNU` |
| CA9.4 | **Étant donné** un client qui a déjà acheté la quantité maximale autorisée pour un produit, **quand** il le commande de nouveau, **alors** la commande passe à `REFUSEE` avec le motif `LIMITE_PAR_CLIENT` |
| CA9.5 | **Étant donné** un produit en S exemplaires et N commandes simultanées d'un exemplaire (N > S), **alors** exactement S commandes sont confirmées, N − S sont refusées pour rupture, et le stock n'est jamais négatif (vérifié par le [test de charge « figurine exclusive »](test-de-charge-figurine-exclusive.md) : 200 commandes pour 50 exemplaires) |
| CA9.6 | **Étant donné** un événement de la saga reçu deux fois, **alors** il n'a d'effet qu'une fois : une seule réservation, un seul changement de statut |

### US10 : suivre mes commandes

> **En tant que** membre, **je veux** suivre le statut de mes commandes, **afin de** savoir si mon achat est confirmé.

Service : `commandes` · Priorité : indispensable

| # | Critère d'acceptation |
| --- | --- |
| CA10.1 | **Étant donné** un membre connecté, **quand** il consulte ses commandes, **alors** il les voit des plus récentes aux plus anciennes, avec leur statut, leur montant si elles sont confirmées et leur motif si elles sont refusées |
| CA10.2 | **Étant donné** deux membres, **quand** l'un consulte ses commandes ou le détail d'une commande, **alors** il ne voit que les siennes : la commande d'un autre membre est introuvable (404) |
| CA10.3 | **Étant donné** une commande en attente, **quand** la saga se termine, **alors** le front affiche le nouveau statut sans que le membre ait à recharger la page |

### Écrans de l'incrément 2 (front Angular)

| Écran | Accès | User stories |
| --- | --- | --- |
| Boutique : liste des produits filtrable par catégorie | Tout le monde | US6 |
| Produit : détail et bouton « Commander » avec la quantité | Tout le monde (commander : membre connecté) | US6, US8 |
| Mes commandes : liste et statut, mis à jour automatiquement | Membre connecté | US10 |
| Gestion de la boutique : créer un produit, envoyer sa photo, régler son stock | Gestionnaire | US7 |

### Après l'incrément 2 : US13, ajouter une photo à mon annonce

> **En tant que** membre, **je veux** ajouter une photo à mon annonce de troc, **afin que** les autres membres voient l'objet proposé.

Service : `troc` · Priorité : importante

Mêmes exigences de sécurité que la photo d'un produit (ADR 003). La photo est **modérée avec l'annonce** : une annonce retirée emporte sa photo. Sa mise en cache est donc limitée à une heure, contre un an pour les images du catalogue, pour qu'une photo retirée disparaisse vite des navigateurs.

| # | Critère d'acceptation |
| --- | --- |
| CA13.1 | **Étant donné** l'auteur d'une annonce publiée, **quand** il envoie une photo JPEG, PNG ou WebP, **alors** elle est réencodée en JPEG sans métadonnées (dont la position GPS), remplace la précédente, et s'affiche dans la liste et le détail de l'annonce |
| CA13.2 | **Étant donné** un fichier d'un autre type (SVG, PDF…), illisible, aux dimensions excessives ou de plus de 5 Mo, **quand** il est envoyé, **alors** il est refusé (400, ou 413 pour la taille) avec un message clair, et la photo courante est conservée |
| CA13.3 | **Étant donné** une annonce publiée, **quand** un autre membre tente d'y ajouter une photo, **alors** la demande est refusée (403) ; sans jeton, 401 ; pour une annonce retirée, clôturée ou inexistante, 404 |
| CA13.4 | **Étant donné** une annonce avec photo, **quand** elle est retirée par la modération ou clôturée, **alors** sa photo n'est plus servie (404). Elle reste en base avec l'annonce, pour la traçabilité |
| CA13.5 | **Étant donné** une annonce sans photo, **quand** elle est consultée, **alors** elle s'affiche normalement : la photo est facultative |

### Après l'incrément 2 : US14, lire les actualités et les articles

> **En tant qu'**internaute, **je veux** lire les actualités et les articles de fond de la maison, **afin de** suivre la vie de la communauté (festival, Evil Ed, fanzine) et découvrir son univers.

Épopée E6 · Front uniquement · Priorité : importante

Pour le prototype, les articles sont écrits dans le front (décidé le 29/12/2026) : un service éditorial avec back-office de rédaction n'apporterait rien de plus à la démonstration. Ce service viendra avec l'épopée E6 complète.

| # | Critère d'acceptation |
| --- | --- |
| CA14.1 | **Étant donné** un internaute, connecté ou non, **quand** il ouvre le journal, **alors** il voit tous les articles, du plus récent au plus ancien, avec leur rubrique (actualité, dossier, conseils), leur date et leur durée de lecture |
| CA14.2 | **Étant donné** un article, **quand** il est ouvert, **alors** il s'affiche en entier avec son auteur, et le titre de l'onglet reprend celui de l'article ; trois autres articles sont proposés à la suite |
| CA14.3 | **Étant donné** une adresse d'article inconnue, **quand** elle est ouverte, **alors** la page l'indique et renvoie vers la liste des articles |
| CA14.4 | **Étant donné** un internaute sur la page d'accueil, **alors** il voit la présentation de la maison, les trois derniers articles, et les dernières nouveautés de la boutique et du troc ; si un service ne répond pas, le reste de la page reste lisible |

| Écran | Accès | User stories |
| --- | --- | --- |
| Accueil : présentation de la maison, univers, nouveautés de la boutique, dernières annonces, derniers articles | Tout le monde | US14, US6, US1 |
| Le journal : liste des articles et lecture d'un article | Tout le monde | US14 |

### Après l'incrément 2 : US15, contacter l'auteur d'une annonce

> **En tant que** membre intéressé par une annonce de troc, **je veux** écrire à son auteur, **afin de** nous organiser pour l'échange ou le don sans quitter la plateforme.

Épopée E4 · Service : `troc` · Priorité : importante

Les coordonnées sont interdites dans les annonces : les échanges doivent passer par la plateforme. Une messagerie privée par annonce, dans le service `troc`, sans temps réel, est décidée le 29/12/2026 ([ADR 004](../decisions/004-messagerie-troc-par-interrogation.md)). Le chat WebSocket reste prévu en V1.

| # | Critère d'acceptation |
| --- | --- |
| CA15.1 | **Étant donné** une annonce publiée, **quand** un membre autre que son auteur la contacte avec un message, **alors** une conversation privée est créée avec ce message. S'il la recontacte, le message s'ajoute à la même conversation. Un visiteur ne peut pas contacter (401) |
| CA15.2 | **Étant donné** l'auteur d'une annonce, **quand** il tente de se contacter lui-même, **alors** la demande est refusée (400). Une annonce inexistante, clôturée ou retirée ne peut pas être contactée (404) |
| CA15.3 | **Étant donné** une conversation, **alors** ses deux membres la voient dans leurs conversations (la plus récente d'abord, avec l'annonce, l'autre membre, le début du dernier message et le nombre de messages non lus), lisent le fil et y répondent. Ouvrir le fil le marque comme lu ; le total des non-lus alimente la pastille de l'en-tête |
| CA15.4 | **Étant donné** une conversation, **quand** un autre membre, même modérateur, tente de la lire ou d'y écrire, **alors** elle est introuvable (404) et n'apparaît pas dans ses conversations |
| CA15.5 | **Étant donné** un message vide, de plus de 1 000 caractères ou contenant des coordonnées (e-mail, téléphone, lien), **alors** il est refusé (400) avec un message d'erreur |
| CA15.6 | **Étant donné** une annonce clôturée ou retirée, **alors** ses conversations restent lisibles, mais on n'y répond plus (409) |

Limites connues : pas de signalement des messages ni de modération (prévus avec le chat de la V1), et les messages d'un compte supprimé restent en base (voir US11).

| Écran | Accès | User stories |
| --- | --- | --- |
| Détail d'une annonce : bouton « Contacter l'auteur » | Membre connecté (autre que l'auteur) | US15 |
| Mes messages : liste des conversations et fil de la conversation choisie | Membre connecté | US15 |

### Versions suivantes

| User story | Décision |
| --- | --- |
| Photo de profil des membres | Non retenue pour le prototype (décidé le 29/12/2026) : elle n'apporte rien de plus à la démonstration que la photo des annonces |

## 6. Définition de « terminé »

Une user story est terminée quand :

- tous ses critères d'acceptation sont couverts par des tests automatisés qui réussissent ;
- la Quality Gate SonarCloud est respectée (indicateurs I1, I2) et aucune vulnérabilité critique ou haute n'est introduite (I3) ;
- la pull request a été relue et tous ses contrôles sont verts ;
- la documentation (README, API) est à jour ;
- la fonctionnalité est déployée et vérifiée sur le cluster.
