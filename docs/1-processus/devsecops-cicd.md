# Cycle DevSecOps et chaîne CI/CD

## Principe

En DevSecOps, la sécurité n'est pas une phase de contrôle placée en fin de projet : chaque étape du cycle de développement porte ses propres mesures de sécurité (approche *shift left*). Une faille détectée pendant le développement coûte beaucoup moins cher qu'une faille découverte en production, et l'équipe n'a pas à choisir entre livrer vite et livrer sûr : les contrôles sont automatisés dans la chaîne de livraison.

## Le cycle de vie

```mermaid
flowchart LR
    P["1. Planifier"] --> C["2. Coder"] --> B["3. Construire"] --> T["4. Tester"]
    T --> L["5. Livrer"] --> D["6. Déployer"] --> E["7. Exploiter"] --> S["8. Surveiller"]
    S -- "retours, incidents, métriques" --> P
```

Le cycle est itératif : chaque itération (sprint de deux semaines) parcourt l'ensemble des étapes. Les retours de la surveillance (incidents, alertes, résultats des tests de charge, nouvelles vulnérabilités) alimentent la planification de l'itération suivante.

## Mesures de sécurité par étape

| Étape | Activités | Mesures de sécurité | Outils | Prévu en V1 |
| --- | --- | --- | --- | --- |
| **1. Planifier** | Backlog, user stories, critères d'acceptation | Exigences de sécurité écrites comme critères d'acceptation (rôles requis, données refusées) · analyse de menaces STRIDE sur les flux sensibles (authentification, échanges entre membres, paiement) · référentiel OWASP ASVS niveau 2 | GitHub Issues, ADR | ✅ |
| **2. Coder** | Développement sur une branche de travail, pull request vers `dev` | Revue de code par pull request · analyse dans l'IDE · aucun secret dans le code (variables d'environnement, fichier `.env` ignoré par Git) · validation des entrées côté serveur | SonarQube for IDE, Git | ✅ |
| **3. Construire** | Compilation, construction des images Docker | Dépendances aux versions figées · images construites en plusieurs étapes, minimales, exécutées par un utilisateur non root · analyse des dépendances | Maven, npm, Docker, Trivy | ✅ |
| **4. Tester** | Tests automatisés, analyses de code | Analyse statique du code (SAST) · détection de secrets dans l'historique · tests des règles d'autorisation (accès refusé sans jeton, avec un mauvais rôle) · analyse dynamique (DAST) | JUnit 5, Testcontainers, Vitest, CodeQL, SonarCloud, Gitleaks, OWASP ZAP | ✅ sauf DAST |
| **5. Livrer** | Publication des images | Analyse des images (vulnérabilités du système et des librairies) · publication uniquement si tous les contrôles sont verts · images identifiées par le commit (traçabilité) | Trivy, GitHub Container Registry | ✅ |
| **6. Déployer** | Synchronisation du cluster avec le dépôt Git | Déploiement uniquement depuis `main` (protégée) · aucune intervention manuelle sur le cluster · TLS sur l'Ingress · secrets Kubernetes · comptes de service à droits minimaux | Argo CD, Kubernetes (Minikube), cert-manager | ✅ |
| **7. Exploiter** | Fonctionnement de la plateforme | Authentification centralisée OpenID Connect · jeton JWT vérifié par la gateway **et** par chaque service · rôles · limitation du débit des requêtes | Keycloak, Spring Cloud Gateway, Spring Security | ✅ |
| **8. Surveiller** | Métriques, journaux, alertes | Alertes sur les erreurs et les temps de réponse · journaux centralisés · analyse hebdomadaire des nouvelles vulnérabilités | Prometheus, Grafana, Loki, Alertmanager | ✅ |

## La chaîne CI/CD

### Principe de fonctionnement

- **Intégration continue (CI)** : chaque pull request vers `dev` ou `main` déclenche **l'ensemble** des contrôles. Un seul workflow, `pipeline.yml`, sert de chef d'orchestre : il appelle les autres workflows dans un ordre garanti. Une étape ne démarre que si les précédentes ont réussi.
- **Livraison continue** : après la fusion dans `main`, les images sont construites, analysées puis publiées sur GitHub Container Registry, identifiées par le commit.
- **Déploiement continu (GitOps)** : Argo CD, installé **dans** le cluster, surveille le dépôt Git. Quand l'état décrit dans le dépôt change, il l'applique au cluster. Le dépôt Git est l'unique source de vérité : le cluster n'est jamais modifié à la main.

Le modèle GitOps est retenu parce que GitHub Actions ne peut pas joindre un cluster local (Minikube). Il est aussi plus sûr qu'un déploiement poussé par la CI : le cluster va chercher les changements, et aucun accès au cluster n'est donné à la CI.

### Schéma détaillé

```mermaid
flowchart TB
    dev(["Développeur"]) -- "pull request vers dev ou main" --> pipeline

    subgraph pipeline ["Pipeline : à chaque pull request (contrôles obligatoires)"]
        direction TB
        subgraph etape1 ["① Contrôles en parallèle"]
            direction LR
            tests["Tests par composant<br/>unitaires · intégration · acceptation<br/>JUnit 5, Testcontainers, Vitest<br/>couverture JaCoCo / Vitest"]
            secu["Sécurité<br/>Gitleaks : secrets<br/>Trivy : dépendances<br/>CodeQL : SAST"]
            sonar["Qualité SonarCloud<br/>dette, duplication,<br/>couverture, hotspots<br/>Quality Gate bloquante"]
        end
        subgraph etape2 ["② Images (si ① est vert)"]
            direction LR
            build["Build des images<br/>Docker multi-étapes,<br/>non root"] --> scan["Scan Trivy<br/>des images"] --> e2e["Test de bout en bout<br/>Docker Compose<br/>+ smoke test"]
        end
        etape1 --> etape2
    end

    pipeline -- "tout est vert : fusion autorisée" --> main[("Branche main<br/>protégée")]

    subgraph livraison ["Après fusion dans main"]
        direction LR
        sonarmain["Analyse SonarCloud<br/>de référence"]
        publish["Build, scan et publication<br/>des images sur ghcr.io"]
    end
    main --> livraison

    subgraph cluster ["Cluster Kubernetes (Minikube)"]
        direction TB
        iu["Argo CD Image Updater<br/>surveille le registre"]
        argo["Argo CD<br/>surveille le dépôt"] --> app["Application déployée<br/>Ingress HTTPS"]
        app --> obs["Observabilité<br/>Prometheus · Grafana · Loki"]
    end

    publish -. "nouvelle image" .-> iu
    iu -- "pull request : nouveau tag<br/>(CI, relecture, fusion)" --> main
    main -. "manifestes k8s/" .-> argo
```

### Mise à jour de la version déployée

Argo CD déploie ce que décrivent les manifestes de `main`. Pour qu'une **nouvelle image** soit déployée, son tag doit donc être écrit dans Git. C'est le rôle d'**Argo CD Image Updater**, en mode pull request :

1. la CI publie une nouvelle image sur ghcr.io ;
2. Image Updater la détecte et ouvre une pull request qui met à jour le tag dans le `kustomization.yaml` concerné ;
3. la pull request suit le circuit habituel : CI, Quality Gate, relecture ;
4. après sa fusion par un humain, Argo CD déploie la nouvelle version.

Ce choix a été fait à l'issue de l'[expérimentation en bac à sable](../2-realisation/experimentation-argocd.md), qui a aussi testé et rejeté la mise à jour directe dans le cluster et le dépôt de configuration séparé. Il est consigné dans l'[ADR 001](../decisions/001-deploiement-argocd-image-updater.md).

### Circuit des branches

| Pull request | Contrôles | Images | Déploiement |
| --- | --- | --- | --- |
| branche de travail → `dev` | Tous | Construites et testées, non publiées | Non |
| `dev` → `main` | Tous | Construites et testées, non publiées | Non |
| Fusion dans `main` | Analyse Sonar de référence | **Publiées** | Pull request ouverte par Image Updater |
| Fusion de la pull request d'Image Updater | Tous (sur la pull request) | Inchangées | **Oui**, par Argo CD |

La branche `main` est protégée par un ruleset GitHub : modification uniquement par pull request, contrôles obligatoires, pas de push forcé, aucun contournement possible.

### Réalisé et restant à faire

| Élément | État |
| --- | --- |
| Chef d'orchestre `pipeline.yml`, protection de `main` | ✅ En place |
| Qualité SonarCloud avec Quality Gate bloquante | ✅ En place |
| Tests par composant | ✅ En place pour les services troc et notifications, la gateway et le front (`ci-troc.yml`, `ci-notifications.yml`, `ci-gateway.yml`, `ci-frontend.yml`), couverture transmise à Sonar · à ajouter pour chaque nouveau composant |
| Sécurité (Gitleaks, Trivy, CodeQL) | ✅ En place (`securite.yml`), aussi chaque lundi |
| Images (build, scan, test de fumée, publication) | ✅ En place (`images.yml`) : images construites, scannées et testées sur chaque pull request, publiées sur ghcr.io après fusion sur `main` |
| Déploiement GitOps par Argo CD et Image Updater | ✅ En place sur le cluster du projet (`k8s/argocd/`, `scripts/k8s-argocd.sh`) |
| Test de charge (k6) | ✅ Campagne réalisée sur le cluster (`tests/charge/`, `scripts/test-charge.sh`) : indicateur I4 respecté, point de rupture identifié ([rapport](../2-realisation/test-de-charge.md)) |
| Supervision (métriques, journaux, alertes) | ✅ En place sur le cluster (`k8s/supervision/`, `scripts/k8s-supervision.sh`) : 12 alertes, tableau de bord Grafana · pas encore de canal de notification des alertes |

## Les tests automatisés

| Type | Ce qui est vérifié | Outils | Quand |
| --- | --- | --- | --- |
| **Unitaires** | La logique métier d'une classe, isolée de ses dépendances (règles de gestion, validations) | JUnit 5, Mockito, AssertJ · Vitest (front) | Chaque pull request |
| **Intégration** | Un service complet avec ses vraies dépendances : API REST, base PostgreSQL, Kafka, sécurité (jeton absent, rôle insuffisant) | Spring Boot Test, Testcontainers | Chaque pull request |
| **Acceptation** | Un test par critère d'acceptation des user stories, écrit au format *Étant donné / Quand / Alors* | JUnit 5, REST Assured | Chaque pull request |
| **Bout en bout (smoke)** | Les composants ensemble, depuis les images construites : disponibilité, parcours authentifié Keycloak → gateway → service → base | Docker Compose, script `curl` / `jq` | Chaque pull request (étape Images) |
| **Sécurité statique** | Failles dans le code (injections, mauvaise configuration), secrets, dépendances et images vulnérables | CodeQL, SonarCloud, Gitleaks, Trivy | Chaque pull request + chaque semaine |
| **Sécurité dynamique** | Failles visibles depuis l'extérieur sur l'application en fonctionnement (en-têtes, cookies, injections) | OWASP ZAP (baseline) | Cible : à intégrer après la V1 |
| **Charge** | Temps de réponse et taux d'erreur quand le nombre d'utilisateurs augmente, point de rupture | k6 | Campagnes ponctuelles, en démonstration |

**k6** est retenu pour les tests de charge plutôt que JMeter : les scénarios s'écrivent en code (versionnés et relus comme le reste), et les seuils de l'indicateur I4 s'y déclarent directement (`p(95)<500`, taux d'erreur `<1%`). Le test échoue automatiquement s'ils ne sont pas respectés.

## Correspondance entre outils et indicateurs

| Outil | I1 Maintenabilité | I2 Tests | I3 Sécurité | I4 Performance | Restitution |
| --- | :---: | :---: | :---: | :---: | --- |
| SonarCloud | ● | ● | ● | | Commentaire sur la PR, tableau de bord, Quality Gate |
| JUnit 5, Testcontainers, REST Assured | | ● | | | Résultat des tests dans la PR |
| JaCoCo, Vitest (couverture) | | ● | | | Rapport transmis à SonarCloud |
| CodeQL | | | ● | | Onglet *Security* de GitHub |
| Trivy | | | ● | | Onglet *Security*, échec du job |
| Gitleaks | | | ● | | Échec du job |
| k6 | | | | ● | Rapport du test, seuils p95 et erreurs |
| Prometheus, Grafana, Alertmanager | | | | ● | Tableaux de bord, alertes |

Chaque indicateur bloquant (I1 à I3) est donc mesuré par au moins un outil exécuté **à chaque pull request**, et son résultat apparaît directement dans la pull request. La décision de fusionner s'appuie sur des mesures, pas sur une impression.
