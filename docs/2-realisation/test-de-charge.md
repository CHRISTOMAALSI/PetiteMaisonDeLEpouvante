# Test de charge : indicateur I4

> Ce rapport porte sur l'incrément 1 (troc et notifications). La boutique de l'incrément 2 a son propre rapport : [test de charge « figurine exclusive »](test-de-charge-figurine-exclusive.md).

## 1. Objectif

Vérifier l'indicateur **I4** (voir [Indicateurs qualité](../1-processus/indicateurs-qualite.md)) sur l'application déployée dans Kubernetes : **p95 < 500 ms et moins de 1 % d'erreurs pour 50 utilisateurs simultanés** sur le parcours de la fonctionnalité métier. Le test répondait à deux autres questions :

1. Comment l'application se comporte-t-elle quand le nombre d'utilisateurs augmente ?
2. Où se situe le **point de rupture**, et qu'est-ce qui lâche en premier ?

## 2. Protocole

### Parcours testé

Le parcours est celui du backlog : consultation des annonces (US1) et publication (US2), complété par les notifications (US4, US5). Chaque utilisateur virtuel est un **membre connecté** qui enchaîne :

1. la liste des annonces, filtrée une fois sur deux par catégorie ;
2. le détail d'une annonce de la liste ;
3. ses notifications ;
4. une fois sur cinq, la publication d'une annonce.

Entre deux actions, il marque une pause de 1 à 3 secondes, comme un humain. À sa première action, il s'abonne à la catégorie des annonces de test : chaque publication produit donc des notifications, ce qui fait aussi travailler le chemin asynchrone (outbox, Kafka, service notifications).

### Pourquoi des membres connectés

La gateway limite le débit à 10 requêtes par seconde **par utilisateur connecté, ou à défaut par adresse IP**. Or k6 tourne sur un seul poste : des visiteurs anonymes partageraient une seule adresse, donc une seule limite, et le test mesurerait surtout des refus 429. Chaque utilisateur virtuel a donc son propre compte (`charge-001` à `charge-200`), comme de vrais membres.

Les solutions écartées :

- **relever la limite pendant le test** : on mesurerait un système différent de la production ;
- **falsifier l'adresse IP** (`X-Forwarded-For`) : impossible, la gateway ne fait confiance qu'à l'Ingress.

La connexion passe par le **vrai parcours du front** : page de connexion Keycloak, code d'autorisation avec PKCE, puis renouvellement du jeton (valable 5 minutes). Aucune porte dérobée n'a été ouverte pour le test.

### Profils

| Profil | Charge | Durée | Rôle |
| --- | --- | --- | --- |
| `charge` | 50 membres simultanés (montée en 1 min, palier de 4 min) | 5 min 30 | Vérifier I4 |
| `montee` | Paliers de 1 min à 50, 100, 150 et 200 membres | 8 min 30 | Comportement quand la charge augmente |
| `rupture` | Parcours enchaînés **sans pause**, à un débit imposé croissant : 10 à 300 parcours/s (environ 1 000 requêtes/s visées) | 8 min | Trouver le point de rupture |

### Seuils intégrés au script

Le script k6 échoue (code de sortie non nul) si un seuil est dépassé :

- p95 des appels de l'API < 500 ms ;
- moins de 1 % d'échecs. Est compté comme échec **tout ce qui n'est pas une réponse 2xx ou 3xx**, ce qui est plus strict que I4 (seulement les 5xx et les délais dépassés) ;
- aucune réponse 429.

La connexion Keycloak est mesurée à part : elle ne fait pas partie des appels de l'API.

## 3. Environnement

| Élément | Valeur |
| --- | --- |
| Cluster | Minikube (profil `petitemaison-k8s`), un seul nœud, Kubernetes 1.37 |
| Poste | 8 cœurs, 32 Go, **partagés** entre le cluster, k6 et le reste du poste |
| Application | Images `sha-bf04559`. 2 exemplaires de la gateway, de troc, de notifications et du front ; 1 Keycloak, 1 PostgreSQL, 1 nœud Kafka |
| Ressources réservées | Gateway, troc, notifications : 200m CPU et 384 Mi de mémoire (maximum) chacun, sans plafond CPU |
| Outil | k6 2.4.0 (conteneur), branché sur le réseau Docker du cluster. Les requêtes passent par l'Ingress en HTTPS, comme celles d'un navigateur |
| Observation | Tableau de bord Grafana « Vue d'ensemble », alertes Prometheus, `kubectl top` |

## 4. Étapes pour reproduire

```bash
./scripts/k8s-comptes-charge.sh              # 200 comptes de test, mot de passe dans un secret du cluster
./scripts/test-charge.sh                     # profil « charge » (I4)
./scripts/test-charge.sh montee
./scripts/test-charge.sh rupture --out csv=/resultats/rupture.csv   # avec le détail de chaque requête
./scripts/k8s-comptes-charge.sh --supprimer  # supprime les comptes, leurs annonces et leurs notifications
```

Les résultats détaillés (JSON, CSV) sont écrits dans `tests/charge/resultats/`, hors de Git.

## 5. Résultats

### Profil `charge` : I4 respecté

| Mesure | Résultat | Seuil I4 |
| --- | --- | --- |
| Requêtes de l'API | 7 204 (environ 25 par seconde sur le palier) | |
| **p95 de l'API** | **33 ms** | < 500 ms |
| **Échecs** | **0 %** | < 1 % |
| Réponses 429 | 0 | |
| p95 par appel | liste 33 ms · détail 27 ms · publication 40 ms · notifications 34 ms | |
| p95 de la connexion Keycloak | 204 ms | |

Pendant le palier, chaque gateway consomme environ 0,2 cœur, troc et notifications 0,1 à 0,17. Le p95 est **15 fois sous le seuil**.

![Grafana pendant le test à 50 membres](images/test-de-charge-50-membres.png)

### Profil `montee` : un débit qui suit la charge

| Membres | Requêtes/s | p50 | p95 | p99 |
| --- | --- | --- | --- | --- |
| 50 | 25 | 8 ms | 15 ms | 20 ms |
| 100 | 50 | 6 ms | 16 ms | 25 ms |
| 150 | 74 | 8 ms | 19 ms | 49 ms |
| 200 | 99 | 8 ms | 24 ms | 55 ms |

Bilan : 28 753 requêtes, **0 % d'échec**, aucun 429, p95 global à 22 ms. Le débit augmente proportionnellement au nombre de membres et le p95 reste stable. Le composant dont la consommation augmente le plus est **PostgreSQL** (jusqu'à 0,3 cœur) : chaque publication crée une notification par abonné, soit jusqu'à 200 écritures par annonce.

### Profil `rupture` : le point de rupture

| Temps | Débit visé | Requêtes/s obtenues | p95 | Ce qui se passe |
| --- | --- | --- | --- | --- |
| 0 à 2 min | 10 à 50 parcours/s | 70 à 160 | 11 à 19 ms | Fonctionnement normal |
| 2 min | 50 à 60 parcours/s | 196 | 185 ms | Premiers ralentissements |
| 2 min 30 à 5 min 30 | 100 à 200 parcours/s | 170 à 400 | **3,4 à 7,6 s** | Effondrement : k6 atteint ses 600 utilisateurs virtuels sans tenir le débit visé, des parcours sont abandonnés |
| 5 min 30 à 8 min | 200 à 300 parcours/s | 100 à 700 | jusqu'à 20 s | **Gateways redémarrées** : 40 000 réponses 503 et 10 000 réponses 502 |

Bilan : 129 590 requêtes, p95 global à 4,1 s, 39 % d'échecs.

**Point de rupture : entre 200 et 300 requêtes par seconde**, soit 8 à 12 fois la charge de l'indicateur I4. Au rythme du parcours testé (une requête toutes les 2 secondes par membre), cela représente environ **400 membres actifs en même temps**.

![Grafana pendant les profils montee et rupture](images/test-de-charge-montee-rupture.png)

### Ce qui a lâché, dans l'ordre

1. **Le processeur du nœud.** Au moment de l'effondrement :
   - les deux gateways consomment ensemble jusqu'à 2,7 cœurs ;
   - PostgreSQL 1,3 cœur ;
   - Keycloak 1,2 cœur ;
   - troc 0,5 cœur par exemplaire.

   Avec k6 (0,7 cœur au plus) et le reste du poste, les 8 cœurs sont saturés. k6 n'est pas le facteur limitant.
2. **Les connexions.** Pour tenir le débit visé, k6 a créé 400 utilisateurs virtuels de plus, qui se sont tous connectés en même temps. Vérifier un mot de passe est volontairement coûteux (hachage Argon2) : le p95 de la connexion a atteint 14 à 38 s, et Keycloak a pris du processeur aux autres composants.
3. **Les sondes de vivacité de la gateway.** Saturée, la gateway a mis plus d'une seconde à répondre à `/actuator/health/liveness`. Kubernetes a conclu qu'elle était bloquée et l'a redémarrée : deux fois pour chaque exemplaire, en même temps. Plus aucune gateway ne répondait, et l'Ingress a renvoyé des 502 et des 503. **La sonde a transformé une surcharge en panne.**

### Ce que la supervision a vu

| Alerte | Déclenchée | Commentaire |
| --- | --- | --- |
| ReponsesLentes (gateway, troc, notifications) | Oui | p95 au-delà de 500 ms |
| AbonneEnRetard | Oui | Jusqu'à 3 000 messages de retard pour le service notifications, résorbés après le test |
| TauxErreursEleve | **Non** | Les 502 et 503 sont produits par l'Ingress, quand plus aucune gateway ne répond. Les services ne les voient pas, et leurs métriques non plus |
| ServiceIndisponible | **Non** | Chaque redémarrage a duré moins que la minute de délai de l'alerte |

Le test a aussi révélé une **fausse alerte**. La règle OutboxBloquee se déclenchait dès que la file de l'outbox restait non vide pendant 2 minutes. Sous charge, des événements attendent presque toujours, alors que tout fonctionne. La règle vérifie maintenant que **des événements attendent et que plus rien n'arrive sur le topic Kafka**. Elle a été validée sur l'historique de Prometheus : elle se déclenche pendant la coupure de Kafka provoquée lors de la mise en place de la supervision, et jamais pendant les trois tests de charge.

## 6. Limites

- **Une seule machine.** Le cluster, k6 et le poste partagent les mêmes 8 cœurs. Les valeurs absolues ne valent pas pour une production. Ce qui compte, c'est le respect du seuil, le comportement quand la charge augmente et l'ordre dans lequel les composants lâchent.
- **Des données qui grossissent.** Chaque campagne ajoute des milliers d'annonces et plus de 100 000 notifications, supprimées à la fin par `scripts/k8s-comptes-charge.sh --supprimer`. Un test sur une base de la taille de la production serait plus représentatif.
- **Limitation de débit par exemplaire.** Les compteurs de la limitation de débit sont en mémoire de chaque gateway : avec 2 exemplaires, un membre peut obtenir jusqu'à 20 requêtes/s au lieu de 10. Le test reste sous les 10 requêtes/s par compte, il n'est donc pas concerné.
- **Pas d'exécution dans la CI.** Un test de charge sur Minikube n'a de sens qu'en campagne ponctuelle. Il est relancé avant chaque mise en production importante et ses résultats sont comparés à ceux-ci.

## 7. Conclusion et suites

**L'indicateur I4 est respecté** : 33 ms de p95 et aucune erreur à 50 membres, et une marge confortable jusqu'à 200 membres (24 ms de p95). Le point de rupture se situe entre 200 et 300 requêtes/s sur ce poste.

Les enseignements alimentent le plan de remédiation :

| Constat | Action proposée |
| --- | --- |
| Les sondes de vivacité redémarrent une gateway surchargée, ce qui aggrave la panne | Sonde de vivacité plus tolérante (délai de réponse et nombre d'échecs plus élevés) : elle doit détecter un processus bloqué, pas un processus lent. La sonde de disponibilité reste stricte, pour ne plus envoyer de trafic à un exemplaire saturé |
| Aucune adaptation automatique à la charge | Autoscaling horizontal (HPA) de la gateway et des services sur le CPU, avec des plafonds de ressources |
| Les erreurs produites par l'Ingress sont invisibles pour la supervision | Collecte des métriques de l'Ingress NGINX et alerte sur ses réponses 5xx |
| Une vague de connexions sature Keycloak | Plusieurs exemplaires de Keycloak ; en production, les sessions durent bien plus longtemps que les jetons, et une vague de connexions simultanées est rare |
| PostgreSQL est le composant le plus sollicité (écriture des notifications) | En production, base managée dimensionnée ; écriture des notifications par lots |
