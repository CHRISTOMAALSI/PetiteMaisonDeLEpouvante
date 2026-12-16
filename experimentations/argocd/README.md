# Bac à sable : Argo CD et Argo CD Image Updater

Fichiers de l'expérimentation menée avant la mise en place du déploiement continu.

| Fichier | Rôle |
| --- | --- |
| `values-argocd.yaml` | Configuration Helm d'Argo CD (minimale) |
| `application-demo.yaml` | Déclaration Argo CD de l'application de démonstration |
| `app-demo/` | Application de démonstration (`podinfo`), dans son état initial |
| `imageupdater-argocd.yaml` | Test T3.1 : Image Updater, méthode `argocd` (rejetée) |
| `imageupdater-git-pr.yaml` | Test T3.2 : Image Updater, méthode `git` en mode pull request (retenue) |

Protocole, étapes pour reproduire et résultats : [docs/2-realisation/experimentation-argocd.md](../../docs/2-realisation/experimentation-argocd.md).

L'historique complet de l'exécution (commits de test, pull request #3 ouverte par Image Updater) se trouve sur la branche `sandbox/argocd`.
