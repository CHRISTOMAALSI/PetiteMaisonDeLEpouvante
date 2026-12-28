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
| **1** | **Troc et notifications** (épopée E4) : un membre publie une annonce, les membres intéressés par sa catégorie sont notifiés | `troc`, `notifications` | **Réalisé en premier** |
| 2 | **Vente** (épopée E1) : catalogue, commande, réservation du stock, mise en vente d'une figurine exclusive en quantité limitée | `catalogue`, `commandes` | Si le temps le permet |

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
| **Visiteur** | Internaute non connecté | Consulter les annonces publiées |
| **Membre** (`MEMBRE`) | Utilisateur inscrit et connecté | Publier des annonces, choisir ses centres d'intérêt, consulter ses notifications |
| **Modérateur** (`MODERATEUR`) | Membre de l'équipe de la Petite Maison | Droits du membre + retirer une annonce non conforme |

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

Service : Keycloak (console de compte) · Priorité : importante

| # | Critère d'acceptation |
| --- | --- |
| CA11.1 | **Étant donné** un membre connecté, **quand** il clique sur « Mon compte » dans l'en-tête, **alors** il arrive sur la console de compte Keycloak, avec un lien de retour vers la plateforme. Un visiteur ne voit pas ce lien |
| CA11.2 | **Étant donné** un membre dans sa console de compte, **alors** il peut modifier son profil, changer son mot de passe et voir ses sessions ouvertes |
| CA11.3 | **Étant donné** un membre qui demande la suppression de son compte, **quand** il s'authentifie à nouveau puis confirme, **alors** son compte est supprimé et il est déconnecté |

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
| Annonces : liste filtrable par catégorie et détail | Tout le monde | US1, et le bouton « Retirer » pour un modérateur (US3) |
| Publier une annonce | Membre connecté | US2 |
| Mon espace : mes centres d'intérêt, mes notifications et mes annonces (avec clôture) | Membre connecté | US4, US5, US12 |
| Mon compte : console de compte Keycloak (profil, mot de passe, sessions, suppression) | Membre connecté | US11 |

La connexion passe par Keycloak (OpenID Connect, Authorization Code + PKCE).

## 5. Backlog de l'incrément 2 (prévisionnel)

| # | User story | Service |
| --- | --- | --- |
| US6 | En tant que visiteur, je consulte le catalogue des produits | `catalogue` |
| US7 | En tant que gestionnaire, j'ajoute un produit et son stock | `catalogue` |
| US8 | En tant que client, je passe une commande (paiement simulé) | `commandes` |
| US9 | Le stock est réservé après une commande, qui est refusée en cas de rupture (saga par événements Kafka) | `catalogue`, `commandes` |
| US10 | En tant que client, je suis le statut de mes commandes | `commandes` |

Les critères d'acceptation de l'incrément 2 seront détaillés au lancement de celui-ci.

## 6. Définition de « terminé »

Une user story est terminée quand :

- tous ses critères d'acceptation sont couverts par des tests automatisés qui réussissent ;
- la Quality Gate SonarCloud est respectée (indicateurs I1, I2) et aucune vulnérabilité critique ou haute n'est introduite (I3) ;
- la pull request a été relue et tous ses contrôles sont verts ;
- la documentation (README, API) est à jour ;
- la fonctionnalité est déployée et vérifiée sur le cluster.
