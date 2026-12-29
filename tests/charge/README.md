# Tests de charge (k6)

Deux scénarios, sur le cluster Kubernetes :

| Scénario | Ce qu'il fait | Rapport |
| --- | --- | --- |
| [parcours.js](parcours.js) | Des membres connectés consultent les annonces, leurs notifications et publient de temps en temps (profils `charge`, `montee`, `rupture`) | [Test de charge](../../docs/2-realisation/test-de-charge.md) |
| [figurine-exclusive.js](figurine-exclusive.js) | Mise en vente d'une figurine exclusive : tous les membres la commandent au même instant (profil `exclusive`) | [Test « figurine exclusive »](../../docs/2-realisation/test-de-charge-figurine-exclusive.md) |

[commun.js](commun.js) regroupe la connexion des comptes de test (parcours du front : Keycloak, PKCE) et les appels de l'API. [figurine-exclusive.jpg](figurine-exclusive.jpg) est une image générée pour le test.

```bash
./scripts/k8s-comptes-charge.sh              # une fois : charge-001 à charge-200 et charge-gestionnaire
./scripts/test-charge.sh                     # profil « charge » : 50 membres (indicateur I4)
./scripts/test-charge.sh montee              # 50 à 200 membres
./scripts/test-charge.sh rupture             # débit croissant sans pause, jusqu'à la rupture
./scripts/test-charge.sh exclusive           # mise en vente : 200 membres, 50 exemplaires
MEMBRES=20 STOCK=5 ./scripts/test-charge.sh exclusive   # mise en vente réduite
./scripts/test-charge.sh charge --vus 3 --duration 30s   # essai rapide (options k6)
./scripts/k8s-comptes-charge.sh --supprimer  # à la fin : comptes et données de test (annonces, notifications, figurines, commandes)
```

- k6 tourne dans un conteneur : rien à installer.
- Le mot de passe des comptes de test reste dans le secret `petitemaison/comptes-charge` : il n'est ni affiché ni écrit dans le dépôt.
- Le script échoue si un seuil est dépassé : indicateur I4 (p95 ≥ 500 ms, 1 % d'échecs ou plus, une réponse 429) et, pour la mise en vente, tout écart sur le nombre de commandes confirmées et refusées ou sur le stock final.
- Résultats dans `resultats/`, hors Git : détail en JSON, **rapport graphique HTML** de k6 (un point toutes les 2 s, à ouvrir dans un navigateur), CSV avec `--out csv=/resultats/<nom>.csv`. Le rapport d'une campagne de référence peut être versé dans `docs/2-realisation/rapports/`.
