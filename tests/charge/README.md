# Test de charge (k6)

Scénario [parcours.js](parcours.js) : des membres connectés consultent les annonces, leurs notifications et publient de temps en temps, sur le cluster Kubernetes. Protocole, résultats et analyse : [rapport du test de charge](../../docs/2-realisation/test-de-charge.md).

```bash
./scripts/k8s-comptes-charge.sh              # une fois : 200 comptes charge-001 à charge-200
./scripts/test-charge.sh                     # profil « charge » : 50 membres (indicateur I4)
./scripts/test-charge.sh montee              # 50 à 200 membres
./scripts/test-charge.sh rupture             # débit croissant sans pause, jusqu'à la rupture
./scripts/test-charge.sh charge --vus 3 --duration 30s   # essai rapide (options k6)
./scripts/k8s-comptes-charge.sh --supprimer  # à la fin : comptes, annonces et notifications de test
```

- k6 tourne dans un conteneur : rien à installer.
- Le mot de passe des comptes de test reste dans le secret `petitemaison/comptes-charge` : il n'est ni affiché ni écrit dans le dépôt.
- Le script échoue si un seuil de l'indicateur I4 est dépassé : p95 ≥ 500 ms, 1 % d'échecs ou plus, ou une réponse 429.
- Résultats détaillés (JSON, CSV avec `--out csv=/resultats/<nom>.csv`) : `resultats/`, hors Git.
