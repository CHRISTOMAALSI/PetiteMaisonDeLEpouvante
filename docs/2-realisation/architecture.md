# Architecture technique

## 1. Style d'architecture

La plateforme suit une architecture en **microservices** :

- chaque service correspond à un domaine métier (le troc, les notifications, puis le catalogue, les commandes…), possède sa propre base de données et se déploie indépendamment ;
- un **point d'entrée unique** (la gateway) expose l'API au front ;
- les services communiquent **par événements** (Kafka) plutôt que par appels directs : un service n'a pas besoin qu'un autre soit disponible pour fonctionner.

**Pourquoi des microservices ?** Les domaines de la plateforme sont nombreux et indépendants (boutique, fanzine, communauté, puis enchères et diffusion en V2 et V3), et leurs contraintes de charge diffèrent : la boutique subit des pics lors du festival ou d'une mise en vente exclusive, pas l'espace communautaire. Les microservices permettent de faire évoluer et de dimensionner chaque domaine séparément. Le coût de ce choix (complexité de la plateforme, cohérence entre services) est compensé par l'automatisation : CI/CD, déploiement GitOps et observabilité.

## 2. Architecture du prototype (incréments 1 et 2)

```mermaid
flowchart LR
    user(["Navigateur<br/>Angular 22"])

    subgraph k8s ["Cluster Kubernetes (Minikube)"]
        ingress["Ingress NGINX<br/>terminaison TLS<br/>certificats cert-manager"]

        subgraph app ["Namespace petitemaison"]
            front["Front<br/>Angular servi par nginx<br/>non root, CSP"]
            gw["Gateway<br/>Spring Cloud Gateway<br/>vérification JWT, CORS,<br/>limitation de débit"]
            troc["Service troc<br/>Spring Boot 4<br/>vérification JWT + rôles"]
            notif["Service notifications<br/>Spring Boot 4<br/>vérification JWT"]
            catalogue["Service catalogue<br/>Spring Boot 4<br/>vérification JWT + rôles"]
            commandes["Service commandes<br/>Spring Boot 4<br/>vérification JWT"]
            kafka[["Kafka 4<br/>opérateur Strimzi<br/>topics troc.annonces,<br/>commandes.commandes, catalogue.stock"]]
            pg[("PostgreSQL 16<br/>bases troc, notifications,<br/>catalogue, commandes<br/>et keycloak")]
            kc["Keycloak 26<br/>realm petitemaison<br/>rôles MEMBRE, MODERATEUR,<br/>GESTIONNAIRE"]
        end

        subgraph obs ["Namespace monitoring"]
            prom["Prometheus<br/>Alertmanager"]
            graf["Grafana"]
            loki["Loki"]
        end

        argo["Argo CD"]
    end

    user -- "HTTPS" --> ingress
    ingress -- "HTTP" --> front
    ingress -- "HTTP /api" --> gw
    ingress -- "HTTP" --> kc
    user -. "OIDC : Authorization Code + PKCE" .-> kc

    gw -- "REST / JSON + jeton JWT" --> troc & notif & catalogue & commandes
    gw -. "clés publiques JWKS<br/>(lues aussi par chaque service)" .-> kc

    troc & notif & catalogue & commandes & kc --> pg

    troc -- "publie AnnoncePubliee<br/>(outbox)" --> kafka
    kafka -- "consomme<br/>groupe notifications" --> notif
    commandes <-- "saga : CommandeCreee,<br/>StockReserve ou StockRefuse<br/>(outbox)" --> kafka
    catalogue <-- "saga" --> kafka

    prom -. "collecte /actuator/prometheus<br/>de la gateway et de chaque service<br/>(port technique)" .-> gw
    graf --> prom & loki
    argo -. "synchronise depuis Git" .-> app
```

### Rôle de chaque composant

| Composant | Rôle | Exposé hors du cluster |
| --- | --- | --- |
| **Ingress NGINX** | Seule porte d'entrée du cluster. Termine le TLS, redirige HTTP vers HTTPS, aiguille selon le nom d'hôte | Oui (HTTPS uniquement) |
| **Front** | Application Angular, fichiers statiques servis par nginx | Oui, via l'Ingress |
| **Gateway** | Point d'entrée unique de l'API : routage `/api/<service>/**`, vérification du jeton, CORS, limitation de débit | Oui, via l'Ingress (chemin `/api` seulement) |
| **troc** | Annonces : consultation, publication, modération, gestion par l'auteur, photo (US1 à US3, US12, US13), messagerie entre membres (US15). Publie l'événement `AnnoncePubliee` | Non |
| **notifications** | Centres d'intérêt et notifications (US4, US5). Consomme `AnnoncePubliee` | Non |
| **catalogue** | Produits, images et stock de la boutique (US6, US7, US9). Réserve le stock de chaque commande | Non |
| **commandes** | Commandes et leur suivi (US8, US10), paiement simulé | Non |
| **Kafka** | Transport des événements entre services, avec conservation des messages | Non |
| **PostgreSQL** | Une base logique et un utilisateur dédiés par service, plus une base pour Keycloak | Non |
| **Keycloak** | Fournisseur d'identité OpenID Connect : comptes, connexion, rôles, émission des jetons. Pages de connexion aux couleurs du site (thème `petitemaison`) | Oui, via l'Ingress (pages de connexion) |
| **Prometheus, Grafana, Loki** | Métriques, tableaux de bord, journaux centralisés, alertes | Grafana uniquement, via l'Ingress |
| **Argo CD** | Déploiement continu : aligne le cluster sur l'état décrit dans Git | Interface via l'Ingress |

### Adresses

| Adresse | Composant |
| --- | --- |
| `https://petitemaison.local` | Front |
| `https://api.petitemaison.local/api/...` | Gateway |
| `https://auth.petitemaison.local` | Keycloak |
| `https://grafana.petitemaison.local` | Grafana |
| `https://argocd.petitemaison.local` | Argo CD |

## 3. Le parcours principal : de la publication à la notification

```mermaid
sequenceDiagram
    autonumber
    actor B as Membre B
    participant GW as Gateway
    participant T as troc
    participant DBT as Base troc
    participant K as Kafka
    participant N as notifications
    participant DBN as Base notifications
    actor A as Membre A

    B->>GW: POST /api/troc/annonces (jeton JWT)
    GW->>GW: vérifie le jeton (signature, expiration)
    GW->>T: transmet la requête et le jeton
    T->>T: vérifie à nouveau le jeton et le rôle MEMBRE, valide l'annonce
    T->>DBT: une transaction : annonce + événement dans la table outbox
    T-->>B: 201 Created
    loop toutes les 2 secondes
        T->>DBT: lit les événements non publiés
        T->>K: publie AnnoncePubliee (clé = id de l'annonce)
        T->>DBT: marque l'événement comme publié
    end
    K->>N: AnnoncePubliee
    N->>DBN: événement déjà traité ? (idempotence)
    N->>DBN: crée une notification par membre intéressé (sauf l'auteur)
    A->>GW: GET /api/notifications/mes-notifications
    GW->>N: transmet
    N-->>A: notifications de A uniquement (identifié par son jeton)
```

**Pourquoi une table outbox ?** Enregistrer l'annonce en base puis publier sur Kafka sont deux opérations distinctes. Si Kafka est indisponible entre les deux, l'événement serait perdu et personne ne serait notifié. Avec l'outbox, l'annonce et l'événement sont écrits **dans la même transaction** : soit les deux existent, soit aucun. Un processus publie ensuite les événements en attente, et réessaie tant que Kafka ne répond pas (critère CA2.5).

**Pourquoi l'idempotence ?** Kafka garantit qu'un message est livré **au moins une fois** : en cas de panne, un message peut être reçu deux fois. Le service `notifications` mémorise les événements déjà traités et ignore les doublons (critère CA5.5).

## 3 bis. Incrément 2 : la boutique

Deux services s'ajoutent, sur le même modèle que ceux de l'incrément 1 : une base par service, une vérification du jeton dans chaque service, et des échanges par événements Kafka publiés par une outbox.

| Service | Rôle | Échanges |
| --- | --- | --- |
| **catalogue** | Produits, images et stock (US6, US7). Réserve le stock de chaque commande par une requête atomique (US9) | Consomme `CommandeCreee`, publie `StockReserve` ou `StockRefuse` (topic `catalogue.stock`) |
| **commandes** | Commandes des clients et leur suivi (US8, US10). Paiement simulé | Publie `CommandeCreee` (topic `commandes.commandes`), consomme `StockReserve` et `StockRefuse` |

Une commande touche deux bases : elle suit donc une **saga chorégraphiée**, décrite et justifiée dans l'[ADR 002](../decisions/002-saga-commande-choregraphiee.md). Les images des produits sont stockées dans la base de `catalogue` ([ADR 003](../decisions/003-images-en-base.md)). Les deux services figurent sur le schéma de la section 2.

## 4. Choix techniques

| Domaine | Choix | Justification | Alternatives écartées |
| --- | --- | --- | --- |
| **Services** | Java 25, Spring Boot 4.2 | Écosystème complet et mature (sécurité, données, Kafka, métriques), connu de l'équipe | Node.js (écosystème de sécurité moins intégré), Quarkus (moins connu de l'équipe) |
| **Front** | Angular 22, `angular-auth-oidc-client` | Cadre structuré adapté à une équipe junior. La librairie OIDC est générique : changer de fournisseur d'identité ne demande qu'une modification de configuration | React (moins de structure imposée) |
| **Gateway** | Spring Cloud Gateway (WebFlux) | Même écosystème que les services, filtres de sécurité et de limitation de débit intégrés | Kong, Traefik (une technologie de plus à maîtriser) |
| **Identité** | Keycloak 26, OpenID Connect, jetons JWT | Open source, hébergeable en Europe (aucune donnée chez un tiers), standard OIDC, gestion des rôles | Auth0 (service américain, payant), authentification maison (risquée) |
| **Base de données** | PostgreSQL 16, une base par service, migrations Flyway | Relationnel adapté aux données structurées (annonces, commandes), transactions nécessaires à l'outbox, migrations versionnées avec le code | MongoDB (pas de besoin de schéma souple, transactions moins naturelles) |
| **Événements** | Apache Kafka 4 (mode KRaft), opérateur Strimzi | Messages conservés et rejouables, ordre garanti par clé, capacité à absorber des pics. Strimzi déploie et administre Kafka de façon déclarative dans Kubernetes | RabbitMQ (pas de conservation ni de relecture des messages), appels REST directs (couplage fort entre services) |
| **Orchestrateur** | Kubernetes : Minikube pour le prototype, Kubernetes managé européen (OVHcloud, Scaleway) en production | Standard du marché, mêmes manifestes du poste local à la production | Docker Compose seul (ni haute disponibilité ni montée en charge) |
| **Certificats** | cert-manager | Émet et renouvelle les certificats automatiquement. Autorité locale pour le prototype, Let's Encrypt en production | Certificats créés à la main (renouvellement oublié) |
| **Déploiement** | Argo CD (GitOps) | Le cluster suit l'état décrit dans Git, aucun accès au cluster n'est donné à la CI, retour arrière par simple `git revert` | Script `kubectl apply` lancé à la main |
| **Observabilité** | Prometheus, Grafana, Alertmanager, Loki | Standard open source, métriques Spring exposées nativement (Micrometer) | Solutions SaaS (données hors d'Europe, coût) |
| **Protocoles** | HTTPS / REST / JSON (front ↔ API), protocole Kafka (entre services), JDBC (services ↔ bases), OpenID Connect (authentification) | Standards ouverts, outillés et compris par toute l'équipe | gRPC entre services (inutile : les services ne s'appellent pas directement) |

## 5. La sécurité dans l'architecture

La sécurité repose sur plusieurs couches successives (défense en profondeur) : si l'une est contournée, les suivantes protègent encore.

| Couche | Mesure | Ce qu'elle empêche |
| --- | --- | --- |
| **Transport** | HTTPS obligatoire (HTTP redirigé), certificats gérés par cert-manager | L'interception des échanges et des jetons |
| **Exposition** | Seuls le front, la gateway (`/api`), Keycloak, Grafana et Argo CD sont publiés. Les services, Kafka et PostgreSQL ne sont joignables que depuis le cluster | L'accès direct à un service ou à une base depuis l'extérieur |
| **Points techniques** | Les métriques et la santé (`/actuator`) sont servies sur un port séparé, non publié par l'Ingress | La fuite d'informations internes |
| **Authentification** | Keycloak, Authorization Code + PKCE. Le front ne voit jamais de mot de passe | Le vol de mots de passe, l'interception du code d'autorisation |
| **Jeton** | JWT vérifié par la gateway **et** par chaque service (signature, émetteur, expiration) | Un appel qui contournerait la gateway |
| **Autorisation** | Rôles vérifiés dans chaque service. Le membre est identifié par son jeton, jamais par un paramètre de la requête | L'accès aux données d'un autre membre (IDOR), une action réservée aux modérateurs |
| **Entrées** | Validation côté serveur de chaque champ, refus des coordonnées dans les annonces | Les injections, le contournement de la plateforme |
| **Navigateur** | Content-Security-Policy stricte et en-têtes de sécurité servis par nginx, CORS limité à l'origine du front | Les attaques XSS, le clickjacking, les appels depuis un autre site |
| **Abus** | Limitation du débit des requêtes à la gateway | Le déni de service applicatif, le spam d'annonces |
| **Données** | Une base et un utilisateur par service, sans droit sur les autres bases | La propagation d'une compromission à toutes les données |
| **Secrets** | Secrets Kubernetes, jamais dans Git. Jetons de la CI dans les secrets GitHub | La fuite d'identifiants par le dépôt |
| **Conteneurs** | Images minimales, exécution par un utilisateur non root, analysées par Trivy | L'exploitation d'une faille système, l'élévation de privilèges |

Le **filtrage réseau entre les pods** (NetworkPolicies), le chiffrement des échanges internes (mTLS) et la gestion avancée des secrets (Sealed Secrets, coffre-fort externe) ne sont pas mis en place en V1. Ils seront étudiés dans le plan de remédiation.

## 6. Architecture cible

Le prototype s'inscrit dans l'architecture complète de la plateforme. Les nouveaux domaines s'ajoutent comme de nouveaux services, sans modifier les existants : ils s'abonnent aux événements déjà publiés.

```mermaid
flowchart TB
    user(["Navigateur"]) --> ingress["Ingress HTTPS"]
    ingress --> front["Front Angular"]
    ingress --> gw["Gateway"]
    ingress --> kc["Keycloak"]

    subgraph v1p ["Prototype : incrément 1"]
        troc["troc"]
        notif["notifications"]
    end
    subgraph v1i2 ["Prototype : incrément 2"]
        catalogue["catalogue<br/>produits, stock"]
        commandes["commandes"]
    end
    subgraph v1 ["V1 complète"]
        paiement["paiement"]
        fanzine["fanzine<br/>numéros, abonnements, liseuse"]
        reco["recommandations"]
        chat["chat<br/>WebSocket"]
        contenus["contenus éditoriaux"]
    end
    subgraph v2 ["V2 et V3"]
        encheres["enchères"]
        diffusion["diffusion vidéo<br/>Evil Ed, festival"]
    end

    gw --> troc & notif & catalogue & commandes & paiement & fanzine & reco & chat & contenus & encheres & diffusion

    bus[["Kafka : bus d'événements"]]
    troc & catalogue & commandes & paiement & fanzine & encheres <--> bus
    bus --> notif & reco

    paiement -.-> psp["Prestataire de paiement<br/>(européen, conforme DSP2)"]
    fanzine & diffusion -.-> objet[("Stockage objet<br/>numéros, vidéos")]
```

Le service `recommandations`, par exemple, consommera les événements déjà émis (annonces publiées, commandes passées) sans qu'aucun service existant ne soit modifié. C'est l'intérêt de la communication par événements.
