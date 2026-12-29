# Indicateurs qualité

## Objectif

Garantir que la plateforme livrée respecte les exigences de qualité logicielle, en s'appuyant sur le modèle de qualité produit de la norme **ISO/IEC 25010:2023**.

La norme définit neuf caractéristiques : capacité fonctionnelle, efficacité des performances, compatibilité, capacité d'interaction, fiabilité, sécurité, maintenabilité, flexibilité et sûreté. Quatre indicateurs ont été retenus. Ils couvrent les caractéristiques les plus critiques pour le contexte de l'entreprise :

- **Sécurité** : la plateforme est commerciale (paiement, données personnelles). La sécurité est une contrainte forte de l'énoncé.
- **Maintenabilité** : l'équipe est réduite et compte deux développeurs juniors. Le code doit rester simple à faire évoluer pour la V2 (enchères) et la V3 (diffusion du festival).
- **Capacité fonctionnelle et fiabilité** : chaque fonctionnalité livrée doit faire ce que décrit le backlog, sans régression.
- **Efficacité des performances** : la charge est concentrée sur certains moments (sortie d'un numéro du fanzine, festival, figurines exclusives Evil Ed).

## Synthèse

| # | Indicateur | Caractéristiques ISO 25010 | Seuil | Outils | Mode |
| --- | --- | --- | --- | --- | --- |
| I1 | Ratio de dette technique et duplication du nouveau code | Maintenabilité | Note A (ratio ≤ 5 %), duplication ≤ 3 % | SonarCloud | **Bloquant** (Quality Gate) |
| I2 | Couverture et réussite des tests | Capacité fonctionnelle, fiabilité | Couverture ≥ 80 % du nouveau code, 100 % des tests réussis | JUnit 5, Testcontainers, JaCoCo, Vitest, SonarCloud | **Bloquant** |
| I3 | Vulnérabilités critiques et hautes | Sécurité | 0 critique, 0 haute non justifiée, 100 % des Security Hotspots revus | CodeQL, Trivy, Gitleaks, SonarCloud | **Bloquant** |
| I4 | Temps de réponse p95 et taux d'erreur sous charge | Efficacité des performances, fiabilité | p95 < 500 ms et erreurs < 1 % à 50 utilisateurs simultanés | k6, Prometheus, Grafana | **Suivi et alerte** |

Les indicateurs I1 à I3 sont des **barrières** : ils sont évalués à chaque pull request, et une pull request qui ne les respecte pas ne peut pas être fusionnée (contrôle obligatoire du ruleset de `main`). L'indicateur I4 est une **surveillance** : il est mesuré par des campagnes de tests de charge et suivi en continu en exploitation, avec des alertes.

## Détail des indicateurs

### I1 : ratio de dette technique et duplication

| | |
| --- | --- |
| **Caractéristique** | Maintenabilité (sous-caractéristiques : analysabilité, modifiabilité, modularité) |
| **Définition** | *Ratio de dette technique* = coût estimé de correction des problèmes de maintenabilité ÷ coût estimé de développement du code. *Duplication* = part des lignes dupliquées. |
| **Périmètre** | Le **nouveau code** : le code modifié depuis la version précédente |
| **Seuils** | Note de maintenabilité **A** (ratio ≤ 5 %) · duplication ≤ 3 % |
| **Mesure** | SonarCloud, à chaque pull request et à chaque push sur `main` |
| **Restitution** | Commentaire de SonarCloud sur la pull request, tableau de bord du projet |

**Pourquoi cet indicateur ?** La dette technique se constitue par petites touches : une méthode trop longue, un copier-coller, une condition trop complexe. Chaque problème pris isolément paraît anodin. Le ratio mesure leur effet cumulé et le rend visible avant qu'il ne ralentisse l'équipe.

### I2 : couverture et réussite des tests

| | |
| --- | --- |
| **Caractéristiques** | Capacité fonctionnelle (exactitude, complétude) · Fiabilité (absence de défauts) |
| **Définition** | *Couverture* = part des lignes et branches du nouveau code exécutées par les tests automatisés. *Taux de réussite* = tests réussis ÷ tests exécutés. |
| **Seuils** | Couverture ≥ 80 % du nouveau code · 100 % des tests réussis |
| **Tests concernés** | Unitaires (logique métier) · intégration (API et base PostgreSQL réelle via Testcontainers) · acceptation (un test par critère d'acceptation des user stories) |
| **Mesure** | JUnit 5 et JaCoCo (Java), Vitest (Angular). Rapports transmis à SonarCloud |
| **Restitution** | Résultat des tests dans la pull request, couverture dans SonarCloud |

**Pourquoi cet indicateur ?** Une couverture élevée seule ne prouve pas que le logiciel fait ce qui est attendu. C'est pourquoi l'indicateur est associé aux **tests d'acceptation** : chaque critère d'acceptation du backlog est vérifié par un test automatisé. La capacité fonctionnelle est ainsi mesurée par rapport aux exigences, et pas seulement par rapport au code.

### I3 : vulnérabilités critiques et hautes

| | |
| --- | --- |
| **Caractéristique** | Sécurité (confidentialité, intégrité, authenticité, résistance) |
| **Définition** | Nombre de vulnérabilités de sévérité critique ou haute détectées, et part des points sensibles du code (*Security Hotspots*) revus |
| **Seuils** | 0 critique · 0 haute non justifiée · 100 % des Security Hotspots revus |
| **Sources analysées** | Code source (CodeQL, SonarCloud) · dépendances et images Docker (Trivy) · secrets dans l'historique Git (Gitleaks) |
| **Mesure** | À chaque pull request, et chaque semaine pour détecter les vulnérabilités publiées après coup sur des dépendances déjà utilisées |
| **Restitution** | Onglet *Security* de GitHub, SonarCloud |

**Pourquoi cet indicateur ?** Une vulnérabilité n'existe pas seulement dans le code écrit par l'équipe : la majorité du code exécuté provient de dépendances. Une analyse régulière, même sans modification du code, est donc nécessaire. « Non justifiée » signifie qu'une exception reste possible (faux positif, vulnérabilité non exploitable dans notre contexte), mais qu'elle doit être documentée et relue en pull request.

### I4 : temps de réponse p95 et taux d'erreur sous charge

| | |
| --- | --- |
| **Caractéristiques** | Efficacité des performances (comportement temporel, capacité) · Fiabilité (disponibilité) |
| **Définition** | *p95* = temps de réponse en dessous duquel se situent 95 % des requêtes. *Taux d'erreur* = réponses HTTP 5xx ou en dépassement de délai ÷ total des requêtes. |
| **Seuils** | p95 < 500 ms · taux d'erreur < 1 % · pour 50 utilisateurs simultanés sur le parcours de la fonctionnalité métier |
| **Mesure** | Campagnes de tests de charge (k6) · mesures continues en exploitation (Prometheus) |
| **Restitution** | Rapport du test de charge, tableaux de bord Grafana, alertes Alertmanager |

**Pourquoi le p95 et pas la moyenne ?** La moyenne masque les lenteurs : 90 requêtes à 100 ms et 10 requêtes à 3 s donnent une moyenne de 390 ms, qui respecte le seuil, alors qu'un utilisateur sur dix attend 3 secondes. Le p95 de ces mêmes requêtes vaut 3 s : il rend visible ce que vivent les utilisateurs les plus pénalisés.

**Limite connue** : en V1, les mesures sont réalisées sur un cluster Minikube (une seule machine). Les valeurs absolues ne sont donc pas représentatives d'une production. Ce qui compte, c'est leur **évolution** d'une version à l'autre et le **point de rupture** observé lors de la montée en charge.

## Comment ces indicateurs évitent l'accumulation de dette technique

1. **Mesure continue et automatique.** Les indicateurs sont calculés à chaque pull request par la CI, sans intervention humaine. Une dégradation est visible dans la pull request qui l'introduit, au moment où elle coûte le moins cher à corriger : son auteur a le contexte en tête.

2. **Barrières bloquantes.** Les indicateurs I1, I2 et I3 font partie des contrôles obligatoires de la branche `main`. Le code qui dégrade la qualité ne peut pas être fusionné. La dette ne peut donc pas s'accumuler « en attendant de la corriger plus tard ».

3. **Exigence sur le nouveau code (« Clean as You Code »).** Les seuils portent sur le code modifié, pas sur l'ensemble du projet. Chaque modification doit être propre, ce qui reste un objectif atteignable même avec une base de code existante. La qualité globale s'améliore alors mécaniquement : le code ancien est assaini au fil des modifications.

4. **Suivi des tendances.** L'indicateur I4 et l'historique SonarCloud permettent de détecter une dérive lente (le temps de réponse qui augmente de quelques millisecondes à chaque version, la dette totale qui grandit) avant qu'elle ne devienne un problème.

5. **Dette visible et traitée.** Une exception à un seuil (faux positif, dette acceptée volontairement) doit être justifiée et relue en pull request. Elle est tracée, et non oubliée. Le temps de traitement de la dette est réservé dans chaque itération.

## Mise en place

| Indicateur | État |
| --- | --- |
| I1 | Quality Gate SonarCloud active et bloquante sur `main` |
| I2 | À brancher avec le premier service (rapports JaCoCo et Vitest transmis à SonarCloud) |
| I3 | Analyse SonarCloud active ; CodeQL, Trivy et Gitleaks à ajouter au pipeline |
| I4 | Suivi en continu dans Grafana (p95, taux de 5xx) avec les alertes `ReponsesLentes` et `TauxErreursEleve` · test de charge k6 : **respecté**, p95 de 33 ms et 0 % d'erreur à 50 membres, point de rupture entre 200 et 300 requêtes/s ([rapport](../2-realisation/test-de-charge.md)) · mise en vente d'une figurine exclusive (200 commandes dans la même demi-seconde) : **non respecté pendant la rafale**, p95 de 0,9 à 2,5 s, aucune erreur ni survente ([rapport](../2-realisation/test-de-charge-figurine-exclusive.md)) |

L'outillage de chaque indicateur dans le pipeline est détaillé dans le document [Cycle DevSecOps et CI/CD](devsecops-cicd.md).
