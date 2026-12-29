# Documentation : La Petite Maison de l'Épouvante

Documentation du processus de développement et de la V1 de la plateforme. Elle suit les trois phases de la mission.

## 1. Structuration du processus de développement

| Document | Contenu |
| --- | --- |
| [Indicateurs qualité](1-processus/indicateurs-qualite.md) | Les 4 indicateurs (ISO/IEC 25010), leurs seuils, leurs outils, et comment ils évitent l'accumulation de dette technique |
| [Cycle DevSecOps et CI/CD](1-processus/devsecops-cicd.md) | Mesures de sécurité par étape, schéma du pipeline, déploiement GitOps (Argo CD), tests automatisés, correspondance outils et indicateurs |
| [Compétences et formation](1-processus/competences-formation.md) | Cartographie des compétences, recrutements, rôles transverses, formation à la sécurité applicative, montée en compétences au quotidien |

## 2. Développement et déploiement (POC)

| Document | Contenu |
| --- | --- |
| [Exigences et backlog](2-realisation/exigences-backlog.md) | Exigences de la plateforme, périmètre du prototype, backlog de l'incrément 1 (troc et notifications) et de l'incrément 2 (boutique) avec leurs critères d'acceptation |
| [Architecture technique](2-realisation/architecture.md) | Schéma du prototype, parcours publication → notification, choix techniques justifiés, sécurité par couche, architecture cible |
| [Expérimentation en bac à sable : Argo CD](2-realisation/experimentation-argocd.md) | Protocole, environnement, étapes pour reproduire, résultats mesurés, difficultés, limites, conclusion |
| [Test de charge](2-realisation/test-de-charge.md) | Vérification de l'indicateur I4 avec k6 : protocole, résultats à 50 et 200 membres, point de rupture, ce qu'a vu la supervision, suites |
| [Test de charge « figurine exclusive »](2-realisation/test-de-charge-figurine-exclusive.md) | Incrément 2 : 200 membres commandent au même instant une figurine tirée à 50 exemplaires. Aucune survente, analyse des temps, suites. [Rapport graphique k6](2-realisation/rapports/test-de-charge-figurine-exclusive.html) |

## 3. Plan de remédiation

| Document | Contenu |
| --- | --- |
| [Plan de remédiation](3-remediation/plan-de-remediation.md) | Audit de sécurité de la V1 à partir des scans, du test de charge et des métriques : mesures en place, vulnérabilités, préconisations priorisées et justifiées, exemple de remédiation réalisée |

## Décisions techniques

Choix techniques justifiés, au format ADR (Architecture Decision Record) :

| ADR | Décision |
| --- | --- |
| [001](decisions/001-deploiement-argocd-image-updater.md) | Déploiement continu par Argo CD et Image Updater en mode pull request |
| [002](decisions/002-saga-commande-choregraphiee.md) | Saga de commande chorégraphiée par événements Kafka (incrément 2) |
| [003](decisions/003-images-en-base.md) | Images stockées dans la base de chaque service |
| [004](decisions/004-messagerie-troc-par-interrogation.md) | Messagerie du troc par interrogation, avant le chat WebSocket |
