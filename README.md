# La Petite Maison de l'Épouvante

> « Le lieu de rêve pour frissonner »

Plateforme en ligne de La Petite Maison de l'Épouvante : vente de produits dérivés et du fanzine, espace communautaire de troc et de dons entre passionnés.

Projet réalisé dans le cadre de l'évaluation du bloc **« Superviser et assurer le développement des applications logicielles »** (CESI, MAALSI). Il s'agit d'un prototype (V1), pas de l'ensemble des fonctionnalités.

Documentation du projet : [docs/README.md](docs/README.md).

## Organisation du dépôt

### Branches

| Branche | Rôle | Protection |
| --- | --- | --- |
| `main` | Version validée, livrable | Modifiable uniquement par pull request, contrôles de la CI et Quality Gate Sonar obligatoires, pas de force push ni de suppression, aucun contournement |
| `dev` | Intégration du travail en cours | Pas de force push ni de suppression |

Circuit : branche de travail → pull request vers `dev` → pull request de `dev` vers `main`.

### Qualité du code

Analyse SonarQube Cloud lancée par la CI (`.github/workflows/sonar.yml`) :

- sur chaque pull request vers `dev` ou `main`, avec la Quality Gate comme contrôle bloquant ;
- sur chaque push sur `main`, qui sert de référence au « nouveau code ».

Configuration : `sonar-project.properties`. Le jeton d'accès est un secret GitHub (`SONAR_TOKEN`), jamais écrit dans le dépôt.
