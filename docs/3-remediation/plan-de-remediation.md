# Plan de remédiation : analyse de sécurité de la V1

Ce document audite la sécurité de la V1 (incrément troc et notifications). Il s'appuie sur trois sources :
- les résultats des scans du pipeline : Gitleaks, Trivy et CodeQL ;
- le [test de charge](../2-realisation/test-de-charge.md) et les métriques collectées par la supervision (Prometheus, Grafana, Loki) ;
- la revue de la configuration du cluster et de Keycloak.

## 1. Ce qui est déjà en place

| Domaine | Mesure |
| --- | --- |
| Chiffrement | HTTPS sur tous les points d'entrée (Ingress, certificats émis par cert-manager) |
| Identité | Keycloak : authentification par code avec PKCE, jetons de 5 minutes, protection contre le brute-force (blocage après 5 échecs), mots de passe d'au moins 12 caractères avec complexité et historique |
| Autorisation | Rôles vérifiés dans chaque service ; le membre est identifié par son jeton, jamais par un paramètre de la requête |
| Exposition | Seuls le front, la gateway, Keycloak (realm `petitemaison` uniquement) et Grafana sont publiés. Kafka, PostgreSQL et les services métier ne sont joignables que dans le cluster |
| Abus | Limitation de débit à la gateway : 20 requêtes d'un coup, puis 10 par seconde, par membre ou par IP |
| Conteneurs | Utilisateur non root, système de fichiers en lecture seule, élévation de privilèges interdite |
| Secrets | Jamais dans Git : générés dans le cluster par script. Gitleaks bloque tout secret poussé |
| Pipeline | Trivy (dépendances et images) et CodeQL bloquent toute vulnérabilité haute ou critique corrigeable |

Aucune vulnérabilité haute ou critique n'est ouverte à la date de l'audit.

## 2. Vulnérabilités identifiées

| # | Vulnérabilité | Constat (preuve) | Risque | Gravité |
| --- | --- | --- | --- | --- |
| V1 | **Déni de service par saturation** | Test de rupture : effondrement au-delà de 200 à 300 requêtes/s, 39 % d'erreurs. Les sondes de vivacité ont redémarré les deux gateways en pleine charge, ce qui a aggravé la panne. Aucun plafond CPU ni autoscaling | Un pic de trafic ou une attaque modeste rend la plateforme indisponible | **Haute** |
| V2 | **Point d'entrée d'authentification fragile** | Test de rupture : connexions Keycloak jusqu'à 38 s au p95, sur un seul réplica | Une vague de connexions, voulue ou non, bloque l'accès de tous les membres | **Haute** |
| V3 | **Angle mort de la supervision** | Pendant le test de rupture, 50 000 erreurs 502/503 venaient de l'Ingress : l'alerte sur le taux d'erreurs ne s'est pas déclenchée. Les alertes ne sont envoyées à personne | Une attaque ou une panne passe inaperçue | **Moyenne** |
| V4 | **Aucun cloisonnement réseau dans le cluster** | Aucune NetworkPolicy : tout pod peut joindre PostgreSQL, Kafka (sans TLS ni authentification) et l'API d'administration de Keycloak | Un seul composant compromis donne accès à toutes les données | **Moyenne** |
| V5 | **Limitation de débit non partagée** | Les compteurs sont en mémoire dans chaque gateway : avec 2 réplicas, la limite réelle est doublée | Faible aujourd'hui ; la protection disparaît si l'on multiplie les réplicas | **Basse** |
| V6 | **Accès aux outils d'exploitation** | Grafana et Argo CD ont des comptes locaux, hors Keycloak. Le secret d'installation d'Argo CD est toujours présent. Argo CD écrit dans GitHub avec un jeton personnel | Comptes partagés, pas de traçabilité, jeton aux droits trop larges | **Basse** |
| V7 | **Pas de test de sécurité dynamique** | Le pipeline analyse le code et les dépendances, jamais l'application en fonctionnement | Les failles de configuration (en-têtes, CORS, cookies) ne sont pas détectées | **Basse** |

## 3. Préconisations

Classées par priorité. Pour une plateforme associative au trafic modeste, les priorités vont à la disponibilité et à la détection, qui ont été mesurées, avant le durcissement interne.

| Priorité | Action | Vulnérabilité | Justification | Effort |
| --- | --- | --- | --- | --- |
| 1 | Sonde de vivacité tolérante (délai de 5 s, 6 échecs) ; la sonde de disponibilité reste stricte | V1 | Le test l'a montré : c'est le redémarrage des gateways qui a transformé un ralentissement en panne. Une ligne de configuration | Faible |
| 2 | Plafonds CPU et autoscaling (HPA) de la gateway et des services | V1 | Absorbe les pics au lieu de s'effondrer ; les plafonds empêchent un composant d'affamer les autres | Faible |
| 3 | Métriques de l'Ingress NGINX, alerte sur ses 5xx, envoi des alertes (courriel ou messagerie) | V3 | Une alerte que personne ne reçoit ne protège de rien ; l'Ingress voit des erreurs que les services ne voient pas | Faible |
| 4 | Deux réplicas de Keycloak ; limite de débit dédiée sur la page de connexion | V2 | L'authentification est la porte d'entrée de tout le reste | Moyen |
| 5 | NetworkPolicies : chaque service ne joint que sa base et Kafka ; tout le reste est refusé | V4 | Limite l'impact d'une compromission. Le TLS de Kafka et le mTLS entre services viennent ensuite si le contexte l'exige | Moyen |
| 6 | SSO Keycloak pour Grafana et Argo CD, suppression du secret d'installation, GitHub App à la place du jeton personnel | V6 | Un compte nominatif par personne, des droits limités au dépôt | Moyen |
| 7 | Scan dynamique OWASP ZAP (mode « baseline ») dans le pipeline | V7 | Complète l'analyse statique par une vue « attaquant » | Faible |
| 8 | Compteurs de limitation partagés (Redis), **seulement quand l'autoscaling est activé** | V5 | Sans autoscaling, le gain ne justifie pas un composant de plus à opérer | Moyen |

## 4. Exemple de remédiation déjà réalisée

Pendant la mise en place de la supervision, la revue de Keycloak a révélé deux défauts :
- le realm d'administration `master` était joignable depuis l'extérieur ;
- dans le realm `petitemaison`, le client `admin-cli` acceptait une connexion directe par mot de passe, sans passer par la page de connexion.

Ensemble, ils exposaient l'administration de Keycloak à une attaque par force brute.

| Étape | Réalisation |
| --- | --- |
| Correction | Ingress de Keycloak limité à `/realms/petitemaison` et `/resources` ; connexion directe désactivée sur l'`admin-cli` du realm `petitemaison` (commit `42e3e73`) |
| Vérification | Le realm `master` répond 404 depuis l'extérieur ; l'administration reste possible depuis le cluster |
| Déploiement | Par Argo CD après fusion dans `main`, comme tout changement |

Ce cycle (constat, correction, vérification, déploiement GitOps) s'applique à chaque action du plan.

### Deuxième exemple : l'épuisement des connexions à PostgreSQL

Au déploiement de la photo des annonces (US13), Image Updater a mis à jour plusieurs services en même temps. Deux nouveaux exemplaires (`troc`, `catalogue`) ont échoué au démarrage : « remaining connection slots are reserved ». PostgreSQL accepte 100 connexions et chaque exemplaire en réservait 10 (valeur par défaut de HikariCP). Les 4 services à 2 exemplaires en occupaient déjà 88 au repos ; pendant un déploiement, Kubernetes démarre un exemplaire de plus par service avant d'arrêter l'ancien, et la limite était dépassée. Kubernetes a fini par relancer les exemplaires, mais un déploiement de plus aurait pu échouer, ou un exemplaire redémarré se retrouver sans base.

| Étape | Réalisation |
| --- | --- |
| Correction | Pool ramené à 5 connexions par exemplaire dans chaque service (`spring.datasource.hikari.maximum-pool-size`). Le [test de charge « figurine exclusive »](../2-realisation/test-de-charge-figurine-exclusive.md) a mesuré au plus 1 connexion active par service, même pendant la rafale : 5 laissent de la marge |
| Vérification | Environ 40 connexions au repos et 60 pendant un déploiement de tous les services, sous la limite de 100 |
| Déploiement | Par Argo CD après fusion dans `main` |

Pour la production, la même règle s'applique : le nombre d'exemplaires maximal (autoscaling compris) multiplié par la taille du pool doit rester sous la limite de la base, ou passer par un répartiteur de connexions (PgBouncer).
