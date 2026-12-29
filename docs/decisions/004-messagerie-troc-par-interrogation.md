# ADR 004 : messagerie du troc par interrogation, avant le chat WebSocket

- **Statut** : accepté
- **Date** : 29/12/2026
- **Décideur** : Lead Developer

## Contexte

Un membre intéressé par une annonce de troc n'a aucun moyen de joindre son auteur. Les coordonnées (e-mail, téléphone, lien) sont pourtant interdites dans les annonces, pour que les échanges passent par la plateforme et que les membres soient protégés. Il manque donc un moyen de s'organiser (rendez-vous, envoi, contrepartie).

Le chat entre passionnés (épopée E4) est prévu en V1, sous la forme d'un service `chat` temps réel en WebSocket ([architecture cible](../2-realisation/architecture.md)). Ce service demande un nouveau microservice et sa base, une connexion WebSocket authentifiée à travers la gateway et l'Ingress, un relais entre exemplaires et de la modération : plusieurs jours de travail, hors du périmètre du prototype.

## Décision

Une **messagerie privée par annonce**, dans le service `troc`, qui possède déjà les annonces (US15) :

1. **Une conversation par annonce et par membre intéressé**, entre lui et l'auteur, et personne d'autre. Pour tout autre compte, modérateurs compris, la conversation est introuvable (404) : le service ne révèle même pas qu'elle existe.
2. **Pas de temps réel** : le front interroge le service toutes les quelques secondes tant que la conversation est affichée, comme pour le suivi des commandes. Un délai de quelques secondes suffit pour organiser un troc.
3. **Mêmes règles que les annonces** : messages de 1 000 caractères au plus, sans coordonnées. On ne répond plus quand l'annonce est clôturée ou retirée ; le fil reste lisible.
4. **Messages non lus** comptés par le service `troc`, pour la pastille de l'en-tête. Le service `notifications` n'est pas modifié.
5. **Réponses bornées** : les 100 conversations les plus récentes, les 200 derniers messages d'un fil.

## Alternatives écartées

| Alternative | Motif du rejet |
| --- | --- |
| Service `chat` temps réel (WebSocket) dès maintenant | Plusieurs jours de travail (nouveau service, WebSocket authentifié à travers la gateway et l'Ingress, relais entre exemplaires, modération) pour un besoin que l'interrogation couvre |
| Afficher les coordonnées de l'auteur au membre intéressé | Contraire à la règle des annonces : les données personnelles sortent de la plateforme, qui ne protège plus les membres |
| Bouton « Je suis intéressé » qui notifie l'auteur, sans messagerie | Premier contact possible, mais aucun moyen de s'organiser ensuite |

## Conséquences

- **Rien de nouveau à déployer** : deux tables dans la base de `troc` (migration Flyway), cinq routes derrière la gateway existante, aucun manifeste Kubernetes modifié.
- **Charge d'interrogation** : une requête toutes les quelques secondes par conversation affichée, et seulement quand l'onglet est visible. C'est négligeable au volume du prototype.
- **Limites connues** : pas de signalement d'un message ni d'écran de modération (l'interdiction des coordonnées et le cloisonnement limitent les abus) ; les messages d'un membre qui supprime son compte restent en base, comme ses annonces (purge RGPD à prévoir, voir US11).
- **Critère de révision** : le service `chat` WebSocket de la V1 remplacera l'interrogation. La page « Mes messages » du front pourra s'y brancher sans changer d'apparence.
