# La Petite Maison de l'Épouvante

> « Le lieu de rêve pour frissonner »

Plateforme en ligne de La Petite Maison de l'Épouvante : vente de produits dérivés et du fanzine, espace communautaire de troc et de dons entre passionnés.

Projet réalisé dans le cadre de l'évaluation du bloc **« Superviser et assurer le développement des applications logicielles »** (CESI, MAALSI). Il s'agit d'un prototype (V1), pas de l'ensemble des fonctionnalités.

Documentation du projet : [docs/README.md](docs/README.md).

## Démarrage local

Prérequis : Docker (avec Docker Compose v2), `curl` et `jq` pour le script de vérification.

```bash
cd docker
cp .env.example .env              # puis remplacer TOUS les mots de passe
docker compose up -d              # PostgreSQL, Keycloak, Kafka
cd .. && ./scripts/verifier-socle.sh
```

| Composant | Adresse | Remarque |
| --- | --- | --- |
| Console Keycloak | http://localhost:8280 | Identifiants : `KEYCLOAK_ADMIN` / `KEYCLOAK_ADMIN_PASSWORD` du fichier `docker/.env` |
| PostgreSQL | `localhost:5433` | Joignable uniquement depuis ce poste. Une base et un utilisateur par composant : `keycloak`, `troc`, `notifications`, `catalogue`, `commandes` |
| Kafka | `localhost:9095` | Joignable uniquement depuis ce poste. Topics déclarés dans `docker/kafka/topics.sh` |

Les ports diffèrent des ports habituels (5432, 8180, 9094) pour cohabiter avec d'autres projets.

Comptes de test du realm `petitemaison`, **développement uniquement** :

| Compte | Mot de passe | Rôles |
| --- | --- | --- |
| `lucie` | `Lucie#Frisson2026` | MEMBRE |
| `victor` | `Victor#Frisson2026` | MEMBRE |
| `moderateur` | `Moderateur#Frisson2026` | MEMBRE, MODERATEUR |
| `gestionnaire` | `Gestionnaire#Frisson2026` | MEMBRE, GESTIONNAIRE |

Obtenir un jeton en ligne de commande (client `petitemaison-dev`, réservé au développement) :

```bash
TOKEN=$(curl -s -X POST http://localhost:8280/realms/petitemaison/protocol/openid-connect/token \
  -d client_id=petitemaison-dev -d grant_type=password \
  -d username=lucie --data-urlencode 'password=Lucie#Frisson2026' | jq -r .access_token)
```

Le realm, les bases et les topics ne sont créés qu'au premier démarrage. Pour tout réinitialiser : `docker compose down -v`. Sur un socle créé avant l'incrément 2, il faut ajouter `CATALOGUE_DB_PASSWORD` et `COMMANDES_DB_PASSWORD` à `docker/.env`, puis réinitialiser (ou créer à la main les bases `catalogue` et `commandes`, les topics `commandes.commandes` et `catalogue.stock`, le rôle `GESTIONNAIRE` et le compte `gestionnaire`).

### Services métier et gateway

Prérequis : Java 25. Le socle ci-dessus doit tourner (bases des services, Kafka, Keycloak). Les tests utilisent Testcontainers : Docker suffit, le socle n'est pas nécessaire.

```bash
# tests + couverture (target/site/jacoco/index.html), depuis la racine du dépôt
(cd services/troc && ./mvnw verify)
(cd services/notifications && ./mvnw verify)
(cd services/catalogue && ./mvnw verify)
(cd services/commandes && ./mvnw verify)
(cd gateway && ./mvnw verify)

# un terminal par composant, depuis la racine du dépôt
(cd services/troc && ./mvnw spring-boot:run)            # troc : 8081 (port technique 8091)
(cd services/notifications && ./mvnw spring-boot:run)   # notifications : 8082 (port technique 8092)
(cd services/catalogue && ./mvnw spring-boot:run)       # catalogue : 8083 (port technique 8093)
(cd services/commandes && ./mvnw spring-boot:run)       # commandes : 8084 (port technique 8094)
(cd gateway && ./mvnw spring-boot:run)                  # gateway : 8080 (port technique 8090)
```

Le front et les clients passent **uniquement par la gateway** (`http://localhost:8080/api/...`). Elle vérifie le jeton (signature, dates, émetteur, audience), applique le CORS et limite le débit : 20 requêtes en rafale puis 10 par seconde, par utilisateur connecté ou, à défaut, par adresse IP. Au-delà, elle répond 429 avec l'en-tête `Retry-After`. Les rôles sont vérifiés par le service.

Chaque annonce publiée émet l'événement `AnnoncePubliee` sur le topic Kafka `troc.annonces`. L'événement est d'abord enregistré dans la même transaction que l'annonce (table outbox), puis publié toutes les 2 secondes : si Kafka est arrêté, la publication de l'annonce réussit quand même, et l'événement part au retour de Kafka. La jauge `petitemaison_outbox_en_attente` (port technique 8091) indique le nombre d'événements en attente. Pour le vérifier :

```bash
docker stop petitemaison-kafka     # publier une annonce : elle est créée, la jauge passe à 1
docker start petitemaison-kafka    # quelques secondes plus tard, la jauge revient à 0
docker exec petitemaison-kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server kafka:9092 --topic troc.annonces --from-beginning --timeout-ms 5000
```

Le service notifications lit ces événements et crée une notification pour chaque membre intéressé par la catégorie, sauf l'auteur. Un événement reçu deux fois ne crée pas de doublon, et un message invalide est journalisé puis ignoré. Les centres d'intérêt et les notifications d'un membre ne sont accessibles qu'avec son propre jeton.

| Méthode et chemin (via la gateway) | Accès | User story |
| --- | --- | --- |
| `GET /api/troc/annonces?categorie=&page=&taille=` | Public | US1 |
| `GET /api/troc/annonces/{id}` | Public | US1 |
| `GET /api/troc/categories` | Public | US1 |
| `POST /api/troc/annonces` | MEMBRE | US2 |
| `POST /api/troc/annonces/{id}/retrait` | MODERATEUR | US3 |
| `PUT /api/troc/annonces/{id}/photo` (multipart, champ `photo`, auteur de l'annonce) | MEMBRE | US13 |
| `GET /api/troc/images/{imageId}` (photo d'une annonce publiée) | Public | US13 |
| `GET /api/notifications/centres-interet` | MEMBRE | US4 |
| `PUT /api/notifications/centres-interet` avec `{"categories": [...]}` | MEMBRE | US4 |
| `GET /api/notifications/mes-notifications?page=&taille=` | MEMBRE | US5 |
| `POST /api/notifications/mes-notifications/{id}/lue` | MEMBRE | US5 |
| `GET /api/catalogue/produits?categorie=&page=&taille=` | Public | US6 |
| `GET /api/catalogue/produits/{id}` | Public | US6 |
| `GET /api/catalogue/categories` | Public | US6 |
| `GET /api/catalogue/images/{imageId}` | Public | US6 |
| `POST /api/catalogue/produits` | GESTIONNAIRE | US7 |
| `PUT /api/catalogue/produits/{id}/stock` avec `{"stock": 12}` | GESTIONNAIRE | US7 |
| `PUT /api/catalogue/produits/{id}/image` (multipart, champ `image`) | GESTIONNAIRE | US7 |
| `POST /api/commandes` avec `{"produitId": "...", "quantite": 1}` (réponse 202) | MEMBRE | US8 |
| `GET /api/commandes/mes-commandes?page=&taille=` | MEMBRE | US10 |
| `GET /api/commandes/{id}` | MEMBRE | US10 |

Exemple, avec le jeton obtenu ci-dessus :

```bash
curl -s -X POST http://localhost:8080/api/troc/annonces \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"titre":"Figurine Pinhead","description":"Hellraiser, 18 cm, boîte jamais ouverte",
       "categorie":"FIGURINES","type":"ECHANGE","recherche":"Une figurine Leatherface"}'
```

### Front Angular

Prérequis : Node.js 26. Les trois services et la gateway doivent tourner.

```bash
cd frontend
npm ci --ignore-scripts    # versions exactes du package-lock.json, sans scripts d'installation
npm start                 # http://localhost:4200
npm run test:ci           # tests unitaires (Vitest) + couverture (coverage/frontend)
```

Comptes de démonstration (realm Keycloak) : `lucie` et `victor` (membres), `moderateur` (membre et modérateur), `gestionnaire` (membre et gestionnaire de la boutique). Les adresses de l'API et de Keycloak sont lues au démarrage dans `public/config.json` : la même image servira tous les environnements.

| Écran | Accès | User story |
| --- | --- | --- |
| Annonces : liste filtrable par catégorie, puis détail | Public | US1 |
| Publier : formulaire, avec les refus du serveur affichés sous chaque champ | Membre connecté | US2 |
| Détail d'une annonce : bloc « Modération » pour retirer l'annonce avec un motif | Modérateur | US3 |
| Mon espace : centres d'intérêt, notifications (lien vers l'annonce, marquer comme lue) | Membre connecté | US4, US5 |
| Boutique : produits avec photo et prix, filtrables par catégorie, puis détail | Public | US6 |
| Détail d'un produit : choix de la quantité et bouton « Commander » | Membre connecté | US8 |
| Mes commandes : statut, montant et motif de refus, mis à jour automatiquement tant qu'une commande est en attente | Membre connecté | US10 |
| Gestion de la boutique : créer un produit, envoyer sa photo, régler son stock | Gestionnaire | US7 |

La connexion passe par Keycloak (OpenID Connect, Authorization Code + PKCE). Le jeton est renouvelé automatiquement et n'est ajouté qu'aux appels vers l'API. L'en-tête affiche le nombre de notifications non lues, rafraîchi toutes les 30 secondes. Les rôles ne servent qu'à l'affichage : chaque droit est vérifié par le serveur.

### Application complète en conteneurs

Chaque composant a son image (`Dockerfile` dans son dossier) : construction en deux étapes, image d'exécution minimale (JRE ou nginx, sans outil de compilation), utilisateur non root, contrôle de santé. Le front est servi par nginx avec des en-têtes de sécurité (CSP stricte, page non intégrable dans un autre site) ; son `config.json` est généré au démarrage à partir de variables d'environnement, si bien que la même image sert tous les environnements.

```bash
cd docker
docker compose --profile application up -d --build --wait   # socle + services + gateway + front
../scripts/test-fumee.sh                                     # contrôles de bout en bout
docker compose --profile application down                    # arrêter (les données sont conservées)
```

Front : http://localhost:4200 · API : http://localhost:8080/api. Les services métier ne sont pas publiés sur le poste : on ne les joint que par la gateway. Sans `--profile application`, seul le socle démarre (pour lancer les services depuis l'IDE).

Le test de fumée vérifie le front et ses en-têtes de sécurité, l'accès public, le refus sans jeton, l'isolement des services, puis un parcours complet : abonnement de victor, publication par lucie, notification de victor via Kafka, refus du retrait par un membre et retrait par le modérateur.

### Kubernetes (Minikube)

L'application tourne aussi dans un cluster Kubernetes local, en HTTPS : https://petitemaison.local, https://api.petitemaison.local/api, https://auth.petitemaison.local. Installation, secrets et comptes de démonstration : voir [k8s/README.md](k8s/README.md).

La supervision (Prometheus, Grafana, Loki, Alertmanager) y est installée aussi : tableau de bord sur https://grafana.petitemaison.local et alertes sur la disponibilité, les temps de réponse, les événements Kafka et la sécurité. Voir [k8s/README.md](k8s/README.md#supervision--métriques-journaux-alertes).

Un test de charge k6 vérifie l'indicateur I4 sur ce cluster : voir [tests/charge](tests/charge/README.md) et le [rapport](docs/2-realisation/test-de-charge.md).

## Organisation du dépôt

### Branches

| Branche | Rôle | Protection |
| --- | --- | --- |
| `main` | Version validée, livrable | Modifiable uniquement par pull request, contrôles de la CI et Quality Gate Sonar obligatoires, pas de force push ni de suppression, aucun contournement |
| `dev` | Intégration du travail en cours | Pas de force push ni de suppression |

Circuit : branche de travail → pull request vers `dev` → pull request de `dev` vers `main`.

### Intégration continue

Le chef d'orchestre `.github/workflows/pipeline.yml` tourne sur chaque pull request vers `dev` ou `main` et sur chaque push sur `main`. Tous les contrôles sont bloquants :

| Workflow | Contrôle |
| --- | --- |
| `ci-troc.yml` | Compilation, tests unitaires, d'intégration et d'acceptation (PostgreSQL via Testcontainers), couverture JaCoCo |
| `ci-notifications.yml` | Compilation, tests unitaires, d'intégration et d'acceptation (PostgreSQL et Kafka via Testcontainers), couverture JaCoCo |
| `ci-catalogue.yml`, `ci-commandes.yml` | Idem pour les services de la boutique, dont la saga de réservation du stock sur un vrai Kafka |
| `ci-gateway.yml` | Compilation, tests de routage, sécurité, CORS et limitation de débit (avec un faux service), couverture JaCoCo |
| `ci-frontend.yml` | Tests unitaires du front (Vitest) avec couverture, compilation de production |
| `images.yml` | Après tous les autres contrôles : construction des 6 images, scan Trivy (bloquant), démarrage de toute l'application et test de fumée (troc, notifications, boutique et saga). Après fusion sur `main`, publication sur ghcr.io (`ghcr.io/christomaalsi/petitemaison-<composant>`, tags `sha-<commit>` et `latest`) |
| `securite.yml` | Secrets dans tout l'historique (Gitleaks), dépendances vulnérables Maven et npm (Trivy), analyse statique du code Java, TypeScript et des workflows (CodeQL) |
| `sonar.yml` | Analyse SonarQube Cloud et Quality Gate, avec le build et la couverture des CI des composants (les tests ne tournent qu'une fois) |

L'analyse Sonar du push sur `main` sert de référence au « nouveau code ». Configuration : `sonar-project.properties`. Le jeton d'accès est un secret GitHub (`SONAR_TOKEN`), jamais écrit dans le dépôt. `securite.yml` tourne aussi chaque lundi, car de nouvelles failles sont publiées même quand le code ne change pas.
