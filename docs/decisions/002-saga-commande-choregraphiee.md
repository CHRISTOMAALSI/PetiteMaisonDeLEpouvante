# ADR 002 : saga de commande chorégraphiée par événements Kafka

- **Statut** : accepté
- **Date** : 28/12/2026
- **Décideur** : Lead Developer

## Contexte

L'incrément 2 ajoute la vente en ligne (épopée E1), avec deux services qui ont chacun leur base de données :

- `commandes` enregistre la commande du client ;
- `catalogue` détient les produits et leur stock.

Passer une commande touche donc deux bases : impossible de tout faire dans une seule transaction. Il faut pourtant garantir qu'une commande n'est confirmée que si le stock a bien été réservé, et qu'**aucun exemplaire n'est jamais vendu deux fois**. L'enjeu est maximal pour les figurines exclusives Evil Ed : quelques dizaines d'exemplaires, et des centaines d'acheteurs au moment de la mise en vente.

## Décision

Une **saga chorégraphiée** : chaque service réagit aux événements de l'autre, publiés sur Kafka, sans service central qui pilote l'enchaînement.

```mermaid
sequenceDiagram
    actor Client
    participant C as commandes
    participant K as Kafka
    participant S as catalogue

    Client->>C: POST /commandes (produit, quantité)
    C->>C: commande EN_ATTENTE + événement (outbox, même transaction)
    C-->>Client: 202 Accepted
    C->>K: CommandeCreee (topic commandes.commandes)
    K->>S: CommandeCreee
    alt stock suffisant et limite par client respectée
        S->>S: réservation atomique du stock + événement (outbox)
        S->>K: StockReserve (nom, prix unitaire)
        K->>C: StockReserve
        C->>C: paiement simulé (toujours accepté), commande CONFIRMEE
    else rupture, produit inconnu ou limite dépassée
        S->>K: StockRefuse (motif)
        K->>C: StockRefuse
        C->>C: commande REFUSEE (motif)
    end
    Client->>C: GET /commandes/mes-commandes (suivi du statut)
```

Règles retenues :

1. **Outbox des deux côtés** : chaque service écrit son changement d'état et l'événement à publier dans la même transaction, comme `troc` depuis l'incrément 1. Un événement n'est jamais perdu, même si Kafka est indisponible.
2. **Réservation atomique** : `catalogue` retire le stock par une seule requête conditionnelle (« seulement s'il en reste assez »). Deux réservations simultanées ne peuvent pas descendre sous zéro, quel que soit le nombre d'exemplaires du service.
3. **Idempotence** : Kafka garantit une livraison « au moins une fois ». `catalogue` enregistre une réservation par commande (clé : l'identifiant de la commande), et `commandes` ne change le statut que d'une commande en attente. Un événement reçu deux fois n'a aucun effet supplémentaire.
4. **Le prix vient du catalogue** : le client n'envoie que le produit et la quantité. Le nom et le prix unitaire arrivent dans `StockReserve`, ce qui évite qu'un client fixe son propre prix et qu'une commande garde un prix périmé.
5. **Paiement simulé, toujours accepté** : décision du prototype. Il n'y a donc pas d'étape à défaire après une réservation.

## Alternatives écartées

| Alternative | Motif du rejet |
| --- | --- |
| Appel REST direct de `commandes` vers `catalogue` | Couplage fort : si `catalogue` est lent ou indisponible, la commande échoue. C'est précisément ce qui arriverait pendant un pic de vente |
| Transaction distribuée (validation en deux phases) | Verrouille les deux bases en même temps : lente, complexe, mal supportée par Kafka et par les bases managées |
| Saga orchestrée (un service pilote les étapes) | Un composant de plus à écrire, déployer et superviser, disproportionné pour deux services et deux étapes |
| Réservation du stock par `commandes`, avec une copie du stock | Deux sources de vérité pour le stock : la survente redevient possible |

## Conséquences

- **Cohérence à terme** : pendant une à deux secondes, la commande est « en attente ». Le client le voit, puis la page affiche « confirmée » ou « refusée ». La réponse à `POST /commandes` est `202 Accepted`, pas `201 Created`.
- **Pas de compensation** dans le prototype, puisque le paiement est toujours accepté. **Avec un vrai prestataire de paiement**, un refus après réservation devra déclencher un événement `CommandeAnnulee` et la remise en stock (compensation). Le mécanisme d'idempotence par commande la rendra simple à ajouter.
- **Un déroulé réparti** entre deux services, moins lisible qu'avec un orchestrateur. On compense par des tests de bout en bout avec un vrai Kafka, et par la supervision : alerte si des commandes restent en attente au-delà de quelques minutes, ou si l'outbox se bloque.
- **Point de contention assumé** : toutes les réservations d'un même produit verrouillent la même ligne de la base. C'est voulu, c'est ce qui empêche la survente, et le test de charge « figurine exclusive » mesurera ce que cela coûte.
- **Critère de révision** : si la saga dépasse trois étapes (paiement réel, livraison, facturation), passer à une saga orchestrée.
