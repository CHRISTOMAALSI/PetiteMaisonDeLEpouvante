# Compétences et formation

## Point de départ

L'équipe IT a été recrutée pour le projet :

| Membre | Profil |
| --- | --- |
| **Lead Developer** | Architecte logiciel, ancien Lead Developer. Porte l'architecture, les choix techniques, la qualité et l'accompagnement de l'équipe |
| **Alternant A** | Développeur junior en alternance, orienté back-end (Java, Spring) |
| **Alternant B** | Développeur junior en alternance, orienté front-end (Angular) |

Les deux alternants sont présents en entreprise selon un rythme d'alternance : leur disponibilité est partielle, ce qui est pris en compte dans le plan.

## Échelle utilisée

| Niveau | Signification |
| :---: | --- |
| 0 | Ne connaît pas |
| 1 | Notions : peut intervenir avec un accompagnement rapproché |
| 2 | Autonome sur les tâches courantes |
| 3 | Expert : conçoit, tranche les choix techniques et forme les autres |

Une compétence est **couverte** quand au moins une personne est au niveau 2. Elle est **robuste** quand au moins deux personnes sont au niveau 2 : l'absence d'une personne ne bloque alors pas le projet.

## Cartographie initiale

| Domaine | Compétence | Lead Dev | Alternant A (back) | Alternant B (front) | Constat |
| --- | --- | :---: | :---: | :---: | --- |
| Back-end | Java, Spring Boot | 3 | 2 | 1 | Robuste |
| | Spring Security, OAuth 2 / OpenID Connect | 2 | 1 | 0 | ⚠️ Une seule personne |
| | Persistance (JPA, PostgreSQL) | 3 | 2 | 1 | Robuste |
| | Messagerie événementielle (Kafka) | 2 | 0 | 0 | ⚠️ Une seule personne |
| Front-end | Angular, TypeScript | 2 | 1 | 2 | Robuste |
| | Accessibilité (RGAA) | 1 | 0 | 1 | ❌ Non couverte |
| | Conception UX/UI | 1 | 0 | 1 | ❌ Non couverte |
| Qualité | Tests automatisés (JUnit, Testcontainers, Vitest) | 3 | 1 | 1 | ⚠️ Une seule personne |
| | Tests de charge (k6) | 1 | 0 | 0 | ❌ Non couverte |
| | Qualimétrie (SonarCloud) | 2 | 1 | 1 | ⚠️ Une seule personne |
| Sécurité | Sécurité applicative (OWASP Top 10) | 2 | 1 | 1 | ⚠️ Une seule personne |
| | Gestion des identités (Keycloak) | 2 | 0 | 0 | ⚠️ Une seule personne |
| | Outils DevSecOps (Trivy, CodeQL, Gitleaks) | 2 | 0 | 0 | ⚠️ Une seule personne |
| Plateforme | Docker | 3 | 1 | 1 | ⚠️ Une seule personne |
| | Kubernetes | 2 | 0 | 0 | ⚠️ Une seule personne |
| | GitOps (Argo CD) | 1 | 0 | 0 | ❌ Non couverte |
| | CI/CD (GitHub Actions) | 2 | 1 | 1 | ⚠️ Une seule personne |
| | Observabilité (Prometheus, Grafana, Loki) | 1 | 0 | 0 | ❌ Non couverte |
| Pilotage | Architecture microservices | 3 | 1 | 1 | ⚠️ Une seule personne |
| | Agilité (Scrum, backlog, user stories) | 3 | 1 | 1 | ⚠️ Une seule personne |

## Analyse

**Cinq compétences ne sont pas couvertes** : l'accessibilité, la conception UX/UI, les tests de charge, le GitOps et l'observabilité. Or l'accessibilité (RGAA) est une exigence explicite de l'entreprise, et les trois dernières sont nécessaires à la mise en production.

**Le Lead Developer concentre presque toutes les compétences critiques.** Douze compétences reposent sur lui seul. C'est le principal risque du projet : son absence bloquerait la sécurité, la plateforme et l'architecture. Il ne peut pas non plus, à lui seul, concevoir l'architecture, faire les revues, accompagner deux juniors et administrer la plateforme.

**Les deux alternants sont complémentaires mais isolés.** Le front repose sur l'alternant B et le back sur l'alternant A. Sans échange entre eux, chacun devient un point de blocage de son côté.

Ces trois constats se traitent par **trois leviers** : recruter là où la compétence manque, former là où elle existe mais doit être partagée, et organiser le travail pour que les connaissances circulent.

## Recrutements

Les profils recherchés restent volontairement ciblés : chaque recrutement couvre un domaine, sans attendre d'une même personne qu'elle maîtrise tout.

| Poste | Contrat | Compétences attendues | Ce qui n'est **pas** attendu | Justification |
| --- | --- | --- | --- | --- |
| **Ingénieur DevOps / plateforme** | CDI, dès le lancement | Kubernetes, Argo CD, GitHub Actions, observabilité, outils DevSecOps, Docker | Développement des services métier | Cinq compétences de plateforme reposent aujourd'hui sur le Lead Dev ou ne sont pas couvertes. C'est le recrutement le plus urgent : la plateforme doit exister avant le premier déploiement |
| **Designer UX/UI spécialisé en accessibilité** | Prestataire, temps partiel | Conception d'interfaces, RGAA, audit d'accessibilité | Développement Angular | L'accessibilité est une exigence de l'entreprise. Une intervention ponctuelle (maquettes, audits) suffit au volume de travail |
| **Ingénieur QA en automatisation** | CDI, à partir de la phase de montée en charge | Stratégie de test, tests d'acceptation, tests de charge (k6) | Développement de fonctionnalités | Libère le Lead Dev de la stratégie de test, porte les campagnes de charge de l'indicateur I4 |

Aucun poste n'est dédié à la sécurité : pour une équipe de cette taille, un expert sécurité à temps plein serait sous-employé. La sécurité est portée par **toute l'équipe**, avec un relais identifié (voir l'action de formation).

## Rôles transverses

| Rôle | Porté par | Missions |
| --- | --- | --- |
| **Security champion** | Alternant A | Relais sécurité de l'équipe : premier relecteur des pull requests sur les sujets de sécurité, suivi de l'indicateur I3, veille sur les vulnérabilités. Appuyé par le Lead Dev et l'ingénieur DevOps |
| **Relais accessibilité** | Alternant B | Applique les recommandations du designer, vérifie le RGAA dans les pull requests front-end |

Confier ces rôles aux alternants est un choix délibéré : ils les font progresser rapidement sur des sujets recherchés, et ils déchargent le Lead Dev.

## Action de formation : sécurité applicative (OWASP Top 10)

### Pourquoi cette formation

La sécurité est une **contrainte forte** de l'énoncé : la plateforme gère des paiements, des comptes et des échanges entre particuliers. Aujourd'hui, seul le Lead Dev atteint le niveau 2 en sécurité applicative. Les outils automatisés (indicateur I3) détectent une partie des failles, mais ils ne remplacent pas des développeurs qui savent ne pas les introduire. Une faille d'autorisation, par exemple (un membre qui modifie l'annonce d'un autre), n'est généralement détectée par aucun outil.

### Contenu

| | |
| --- | --- |
| **Public** | Les deux alternants et l'ingénieur DevOps. Le Lead Dev co-anime la partie pratique |
| **Objectif** | Savoir reconnaître, éviter et corriger les vulnérabilités du Top 10 de l'OWASP dans notre stack (Spring, Angular, Keycloak) |
| **Format** | 2 jours avec un formateur externe : 1 jour de théorie sur le Top 10, 1 jour d'exercices sur une application volontairement vulnérable (OWASP Juice Shop). Puis un atelier interne d'une demi-journée : revue de sécurité de **notre propre code** |
| **Suivi du security champion** | Une heure par semaine de veille et de revue avec le Lead Dev pendant trois mois, en s'appuyant sur le guide OWASP Security Champions |
| **Calendrier** | Au début de la phase de développement, **avant** la réalisation de l'authentification et des fonctionnalités communautaires |

### Mesure de l'efficacité

L'efficacité est évaluée sur les quatre niveaux du modèle de Kirkpatrick, du ressenti jusqu'au résultat sur le projet :

| Niveau | Question | Mesure |
| --- | --- | --- |
| 1. Réaction | La formation a-t-elle été jugée utile ? | Questionnaire à chaud |
| 2. Apprentissage | Les connaissances sont-elles acquises ? | Quiz avant et après la formation, exercices Juice Shop réussis |
| 3. Comportement | Les pratiques ont-elles changé ? | Commentaires de sécurité dans les revues de code, Security Hotspots revus par les alternants eux-mêmes |
| 4. Résultat | Le produit est-il plus sûr ? | **Indicateur I3** : vulnérabilités introduites par itération, et délai de correction |

Le niveau 4 relie directement la formation aux indicateurs qualité : on attend une baisse du nombre de vulnérabilités et de Security Hotspots introduits par pull request dans les itérations qui suivent la formation.

## Montée en compétences au quotidien

La formation ponctuelle ne suffit pas : les dispositifs suivants font circuler les connaissances en continu.

| Dispositif | Fonctionnement | Effet attendu |
| --- | --- | --- |
| **Revue de code systématique** | Toute modification passe par une pull request relue. Les commentaires expliquent le « pourquoi », pas seulement le « quoi » | Diffusion des bonnes pratiques, montée en niveau des juniors |
| **Pair programming croisé** | Les alternants A et B travaillent régulièrement en binôme sur une fonctionnalité de bout en bout (back et front) | Chacun progresse sur la spécialité de l'autre : la dépendance à une seule personne diminue |
| **Dojo technique** | Une heure toutes les deux semaines, un membre présente un sujet (Kafka, Kubernetes, accessibilité…) à l'équipe | Partage des compétences, prise de parole des juniors |
| **Décisions documentées (ADR)** | Chaque choix technique est consigné avec son contexte et ses alternatives | Les juniors comprennent les choix, l'équipe garde la mémoire des décisions |
| **Documentation d'accueil** | README et documentation du dépôt tenus à jour : comment démarrer, tester, déployer | Une nouvelle recrue est productive en quelques jours |

## Cartographie cible à six mois

Après les recrutements, la formation et six mois de pratique :

| Compétence | Lead Dev | Alt. A | Alt. B | DevOps | UX/UI | QA | Constat |
| --- | :---: | :---: | :---: | :---: | :---: | :---: | --- |
| Java, Spring Boot | 3 | 2 | 2 | 1 | | 1 | Robuste |
| Spring Security, OAuth 2 / OIDC | 3 | 2 | 1 | 1 | | | Robuste |
| Persistance (JPA, PostgreSQL) | 3 | 2 | 1 | 1 | | | Robuste |
| Messagerie événementielle (Kafka) | 3 | 2 | 0 | 2 | | | Robuste |
| Angular, TypeScript | 2 | 2 | 3 | | 1 | 1 | Robuste |
| Accessibilité (RGAA) | 1 | 1 | 2 | | 3 | 1 | Robuste |
| Conception UX/UI | 1 | 0 | 1 | | 3 | | Couverte (prestataire) |
| Tests automatisés | 3 | 2 | 2 | 1 | | 3 | Robuste |
| Tests de charge (k6) | 1 | 0 | 0 | 2 | | 3 | Robuste |
| Qualimétrie (SonarCloud) | 3 | 2 | 2 | 2 | | 2 | Robuste |
| Sécurité applicative (OWASP) | 3 | 2 | 2 | 2 | | 1 | Robuste |
| Gestion des identités (Keycloak) | 2 | 2 | 1 | 2 | | | Robuste |
| Outils DevSecOps | 2 | 2 | 1 | 3 | | | Robuste |
| Docker | 3 | 2 | 2 | 3 | | 1 | Robuste |
| Kubernetes | 2 | 1 | 1 | 3 | | | Robuste |
| GitOps (Argo CD) | 2 | 1 | 1 | 3 | | | Robuste |
| CI/CD (GitHub Actions) | 2 | 2 | 1 | 3 | | 2 | Robuste |
| Observabilité | 2 | 1 | 1 | 3 | | 1 | Robuste |
| Architecture microservices | 3 | 2 | 1 | 2 | | | Robuste |
| Agilité | 3 | 2 | 2 | 2 | 1 | 2 | Robuste |

Toutes les compétences critiques sont désormais tenues par au moins deux personnes. Le Lead Dev n'est plus un point unique de défaillance et peut se consacrer à l'architecture, aux revues et à l'accompagnement. La conception UX/UI reste portée par une seule personne : c'est un risque accepté, puisque le besoin est ponctuel et que la prestation peut être renouvelée ou confiée à un autre prestataire.
