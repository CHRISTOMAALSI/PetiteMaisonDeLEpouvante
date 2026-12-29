# Test de charge « figurine exclusive » (incrément 2)

## En bref

200 membres commandent **au même instant** une figurine exclusive Evil Ed tirée à **50 exemplaires**.

| Question | Réponse |
| --- | --- |
| Un exemplaire peut-il être vendu deux fois ? | **Non.** 50 commandes confirmées, 150 refusées pour rupture, stock final à 0, vérifié dans les deux bases. Résultat identique sur les cinq campagnes (critère **CA9.5 validé sous charge**) |
| Des commandes se perdent-elles ? | **Non.** Les 200 commandes ont reçu leur statut final, sans aucune erreur ni réponse 429 |
| Combien de temps attend le client ? | La commande est enregistrée en 2,5 s au p95 pendant la rafale. Le statut final arrive en moins de 11 s pour 95 % des clients |
| L'indicateur I4 tient-il ? | **Non, pendant la rafale** : p95 de 0,9 à 2,5 s selon les campagnes (seuil : 500 ms). Pendant quelques secondes, le processeur du poste est saturé ; les requêtes attendent surtout dans la gateway |

Rapport graphique de k6, à ouvrir dans un navigateur : [rapports/test-de-charge-figurine-exclusive.html](rapports/test-de-charge-figurine-exclusive.html).

## 1. Objectif

La mise en vente d'une figurine exclusive est le pic de charge le plus dur de la plateforme : quelques dizaines d'exemplaires, des centaines d'acheteurs, et tous cliquent dès l'ouverture (voir [exigences](exigences-backlog.md), section 5). Le test répond à trois questions :

1. **Ne jamais vendre un exemplaire de plus que le stock** (CA9.5), quand toutes les commandes arrivent en même temps. Les tests automatisés le vérifient déjà avec 20 commandes simultanées ; ici, c'est l'application déployée qui est éprouvée.
2. **Ce que coûte le verrou** posé sur la ligne du produit pendant la réservation, choisi dans l'[ADR 002](../decisions/002-saga-commande-choregraphiee.md) : toutes les réservations d'un même produit passent l'une après l'autre.
3. **Ce que coûtent les photos stockées en base** ([ADR 003](../decisions/003-images-en-base.md)) quand tous les clients affichent la fiche du produit au même moment.

## 2. Protocole

Scénario [tests/charge/figurine-exclusive.js](../../tests/charge/figurine-exclusive.js) :

| Phase | Ce qui se passe | Mesuré par les seuils |
| --- | --- | --- |
| Préparation | Le compte `charge-gestionnaire` (rôle GESTIONNAIRE) crée la figurine : 50 exemplaires, exclusive, 2 par client au plus, avec sa photo | Non |
| Avant l'ouverture | Les 200 membres de test (`charge-001` à `charge-200`) se connectent par le vrai parcours du front (Keycloak, PKCE), étalés sur une minute, comme des clients qui attendent la vente | Non |
| **Ouverture** | Tous dans la **même demi-seconde** : fiche du produit, photo, commande d'un exemplaire | Oui |
| Suivi | Chaque membre interroge sa commande chaque seconde jusqu'à son statut final, comme la page « Mes commandes » | Oui |
| Fin | Le stock restant est relu comme un visiteur | Oui |

Un compte par membre : la limite par client est cumulée par compte, et la limitation de débit de la gateway s'applique par utilisateur connecté.

**Seuils** : le script échoue si l'un d'eux n'est pas tenu.

| Seuil | Valeur |
| --- | --- |
| Commandes confirmées | exactement 50 |
| Commandes refusées pour rupture | exactement 150 |
| Commandes refusées pour un autre motif, sans statut final après 60 s, ou non passées | 0 |
| Stock final | 0 |
| p95 des appels de l'API (indicateur I4) | < 500 ms |
| Échecs des appels de l'API (indicateur I4) | < 1 % |
| Réponses 429 | 0 |

La **durée de la saga** est mesurée de la création de la commande à son statut final, à partir des dates enregistrées par le service `commandes`. **L'attente du client** est mesurée du clic à l'affichage du statut final.

## 3. Environnement

Identique au [test de charge de l'incrément 1](test-de-charge.md#3-environnement), avec les services de la boutique :

| Élément | Valeur |
| --- | --- |
| Application | Images `sha-f74af0c`. 2 exemplaires de la gateway, de `catalogue` et de `commandes` ; 1 PostgreSQL, 1 nœud Kafka (topics de la saga en 3 partitions) |
| Ressources réservées | Gateway, `catalogue`, `commandes` : 200m CPU, 384 Mi de mémoire réservés, 768 Mi au plus, sans plafond CPU |
| Poste | 8 cœurs, 32 Go, partagés entre le cluster, k6 et le reste du poste |
| Outil | k6 2.4.0 (conteneur), en HTTPS à travers l'Ingress, comme un navigateur |
| Observation | Rapport graphique de k6 (un point toutes les 2 s), Grafana « Vue d'ensemble », métriques Prometheus des services |

## 4. Étapes pour reproduire

```bash
./scripts/k8s-comptes-charge.sh                    # comptes de test, dont charge-gestionnaire
./scripts/test-charge.sh exclusive                 # 200 membres, 50 exemplaires (environ 2 min 30)
MEMBRES=20 STOCK=5 ./scripts/test-charge.sh exclusive   # mise en vente réduite
./scripts/k8s-comptes-charge.sh --supprimer        # comptes, figurines, commandes et réservations de test
```

Chaque lancement écrit dans `tests/charge/resultats/` (hors Git) le détail en JSON et le **rapport graphique HTML** de k6. Le rapport de la campagne de référence est versé dans [rapports/](rapports/).

## 5. Résultats

Cinq campagnes complètes ont été menées le 29/12/2026. Les chiffres détaillés sont ceux de la campagne de référence, dont le rapport graphique est versé dans [rapports/](rapports/). Sur les cinq, la justesse est **toujours** la même (50 confirmées, 150 refusées, stock à 0) ; le p95 de l'API varie de 0,86 à 2,5 s.

### La règle métier : aucune survente

| Mesure | Résultat | Attendu |
| --- | --- | --- |
| Commandes confirmées | **50** | 50 |
| Commandes refusées pour rupture | **150** | 150 |
| Autres refus, sans réponse, non passées | **0** | 0 |
| Stock final | **0** | 0 |
| Erreurs de l'API · réponses 429 | **0 % · 0** | < 1 % · 0 |

Contrôle dans les bases après le test :

| Base | Contenu pour la figurine |
| --- | --- |
| `catalogue` | stock à 0 ; 50 réservations acceptées pour 50 exemplaires, 150 refusées |
| `commandes` | 50 commandes `CONFIRMEE`, 150 `REFUSEE` (motif `RUPTURE`) |

Les deux services, qui n'ont pas de base commune, sont d'accord commande par commande : la saga a abouti pour chacune.

### Les temps de réponse

| Mesure | p95 | Commentaire |
| --- | --- | --- |
| **Appels de l'API (I4)** | **2 329 ms** | Seuil : 500 ms |
| Commande (`POST /commandes`) | 2 494 ms | Enregistrement de la commande en attente |
| Fiche du produit | 3 091 ms | Les trois appels de l'ouverture partent au même moment |
| Photo du produit | 3 010 ms | |
| Suivi de la commande | 1 037 ms | Appels étalés après la rafale |
| **Saga** (création → statut final) | **9,5 s** (max 9,7 s) | |
| Attente du client (clic → statut affiché) | 10,9 s | |
| Connexion Keycloak, avant l'ouverture | 98 ms | Les connexions étalées sur une minute ne posent aucun problème |

![Rapport k6 de la campagne de référence : débit et p95 pendant la mise en vente](images/test-de-charge-figurine-exclusive-k6.png)

Sur le graphique de k6, les membres attendent l'ouverture déjà connectés (débit quasi nul), puis le débit monte à 130 requêtes par seconde et le p95 à 3 s pendant une dizaine de secondes, avant de redescendre.

Avec une mise en vente réduite (20 membres pour 5 exemplaires), **tous les seuils sont respectés** : p95 de 272 ms, saga en 3,1 s.

## 6. Analyse : où passe le temps

### Un processeur saturé quelques secondes, des requêtes qui attendent dans la gateway

Chaque service enregistre le temps maximal de ses réponses. Pendant la rafale :

| Composant | Temps maximal d'une réponse |
| --- | --- |
| `catalogue` : fiche du produit · photo | 0,28 s · 0,26 s |
| `commandes` : commande · suivi | 1,13 s · 0,64 s |
| **gateway** (mêmes requêtes, vues de l'entrée) | **2,61 s** |

Les services répondent vite ; la gateway met jusqu'à 2,6 s pour les mêmes requêtes. Les requêtes de la rafale **attendent donc dans la gateway**, avant d'atteindre les services.

La cause est le **processeur, saturé pendant quelques secondes**. Mesures prises seconde par seconde pendant une campagne :

| Mesure au moment de l'ouverture | Valeur |
| --- | --- |
| Poste entier | 7,4 cœurs sur 8 |
| Nœud Kubernetes | 6,5 cœurs |
| k6 | 0,8 cœur : l'outil de test n'est pas le facteur limitant |
| `commandes` (2 exemplaires) | 1,5 cœur : enregistrement des commandes et des événements, validation des jetons |
| Gateway (2 exemplaires) | 0,9 cœur |
| `catalogue` (2 exemplaires) | 0,7 cœur : réservations, fiche et photo |
| PostgreSQL · Kafka | 0,3 · 0,2 cœur |

Toutes les requêtes arrivent en même temps, et chacune fait travailler gateway, service, base et Kafka : pendant ces quelques secondes, les composants se disputent les 8 cœurs du poste. La gateway, premier composant traversé, accumule l'attente. Cela explique aussi la **dispersion d'une campagne à l'autre** (p95 de 0,86 à 2,5 s) : elle dépend de ce que fait le reste du poste à cet instant.

Ont été écartés :

- **la base** : au plus une connexion active par service, aucune attente de connexion (pools HikariCP) ;
- **la limitation de débit** : aucune réponse 429, et son filtre ne bloque pas ;
- **un plafond CPU** qui briderait un service : il n'y en a pas.

S'y ajoutent, hors de la durée mesurée, **200 négociations TLS simultanées** à l'Ingress, au premier appel de l'API de chaque membre : 0,5 s au p95, 2,7 s au pire.

### La saga : le prix du verrou et de l'outbox

La saga prend 9,5 s au p95 pour 200 commandes, contre 3 s pour 20. Deux causes s'additionnent :

1. **Le verrou sur le produit (ADR 002).** Les 200 réservations de la même figurine passent l'une après l'autre : `catalogue` a cumulé 24 s de traitement pour les 200 messages, attente du verrou comprise (0,5 s au pire pour un message). C'est le coût assumé de la garantie « jamais de survente ».
2. **L'outbox**, interrogée toutes les 2 secondes et qui publie un événement à la fois : jusqu'à 20 réponses de stock attendent leur publication. La saga traverse deux outbox (`commandes` puis `catalogue`).

Pour le client, l'effet reste lisible : sa commande est enregistrée « en attente », puis la page affiche le statut final sans qu'il recharge (CA10.3).

### Les photos en base (ADR 003)

200 photos lues en base dans la même seconde : 0,26 s au plus dans `catalogue`, PostgreSQL à 0,1 cœur. **Stocker les images en base n'est pas un problème à cette échelle.** Le cache immuable des navigateurs, que k6 n'utilise pas, réduirait encore cette charge.

### Un service froid est plus lent

Le tout premier essai, lancé sur des services qui n'avaient encore reçu aucune commande, donnait 1,5 s au p95 pour **20** commandes, contre 0,3 s une fois les services sollicités. C'est le temps de chauffe de la JVM (compilation à la volée, ouverture des connexions). **Déployer juste avant une mise en vente pénaliserait les premiers clients.**

## 7. Ce que la supervision a vu

![Grafana pendant la mise en vente](images/test-de-charge-figurine-exclusive.png)

| Alerte | État | Commentaire |
| --- | --- | --- |
| ReponsesLentes (gateway) | En attente, non déclenchée | La rafale dure moins que les 5 minutes de délai de l'alerte : un pic de quelques secondes ne réveille personne, c'est voulu |
| OutboxBloquee (`commandes`) | En attente un instant, non déclenchée | Des événements attendaient avant la première publication. La règle ajoutée après le test de l'incrément 1 a évité une fausse alerte |
| TauxErreursEleve, ServiceIndisponible, MessagesInvalidesIgnores | Non | Aucune erreur, aucun redémarrage |

Le tableau de bord montre l'outbox de `catalogue` monter à 20 événements puis se vider, et le CPU de Keycloak pendant la minute de connexions. Il **lisse la rafale** : Prometheus relève les métriques toutes les 15 s et les débits sont calculés sur 30 s à une minute, d'où 15 requêtes/s affichées pour des pointes à 130, et 3,3 cœurs pour le cluster quand il en consomme 6,5. Pour un événement de quelques secondes, le rapport de k6, les temps maximaux relevés par les services et des mesures à la seconde sont les bonnes sources.

## 8. Limites

- **Une seule machine**, comme pour l'incrément 1 : les valeurs absolues ne valent pas pour une production ; la justesse, elle, ne dépend pas de la machine.
- **200 acheteurs au plus**, un par compte de test. Une vraie mise en vente pourrait en attirer davantage ; les conclusions sur la gateway s'appliqueraient d'autant plus.
- **Une ouverture « parfaite »** : 200 clics dans la même demi-seconde. De vrais clients s'étalent sur quelques secondes, ce qui allège le pic.
- **Pas de navigateur** : k6 ne met pas les photos en cache et ouvre une connexion par membre.

## 9. Conclusion et suites

**La garantie métier tient sous charge** : sur 200 commandes simultanées pour 50 exemplaires, aucune survente, aucune commande perdue, aucune erreur. Le choix de la saga avec verrou et outbox (ADR 002) est validé.

**L'indicateur I4 n'est pas tenu pendant la rafale** (p95 de 0,9 à 2,5 s). Le parcours ralentit sans casser : chaque client a obtenu sa réponse. Pendant quelques secondes, le processeur du poste est saturé et les requêtes attendent dans la gateway ; ni la base ni la saga ne sont en cause.

| Constat | Action proposée |
| --- | --- |
| Une rafale sature le processeur quelques secondes ; les requêtes attendent dans la gateway (2,6 s, contre 0,3 s dans les services) | Plafonds CPU et autoscaling de la gateway et des services, déjà proposés au [plan de remédiation](../3-remediation/plan-de-remediation.md), sur plusieurs nœuds en production. L'autoscaling réagit en dizaines de secondes : pour une vente annoncée, **augmenter le nombre d'exemplaires avant l'ouverture** |
| `commandes` est le service le plus gourmand pendant la rafale | Profiler l'enregistrement d'une commande (validation du jeton, écriture de la commande et de l'événement) avant d'ajouter des exemplaires |
| Un service qui vient de démarrer pénalise les premiers clients | Ne pas déployer juste avant une mise en vente ; préchauffer les services (quelques requêtes du parcours) après chaque déploiement |
| La saga dure une dizaine de secondes pour 200 commandes | Acceptable en V1 : le client suit son statut sans recharger. Si la vente grossit : publication de l'outbox par lots et intervalle plus court ; au-delà, une file d'attente virtuelle devant la vente, qui laisse entrer les clients par vagues |
| Grafana lisse un pic de quelques secondes | Pour ce scénario, s'appuyer sur le rapport de k6 et les temps maximaux des services ; un panneau des temps maximaux par service compléterait le tableau de bord |
