# ADR 001 : déploiement continu par Argo CD et Image Updater en mode pull request

- **Statut** : accepté
- **Date** : 16/12/2026
- **Décideur** : Lead Developer

## Contexte

La plateforme est déployée sur Kubernetes. Le déploiement doit être automatique, tracé et réversible, et respecter la protection de la branche `main` : toute modification passe par une pull request, dont la fusion exige la réussite de la CI et de la Quality Gate.

GitHub Actions ne peut pas joindre le cluster du prototype (Minikube, sur un poste local). Il faut aussi décider comment une **nouvelle image**, publiée par la CI sur ghcr.io, se traduit par un déploiement.

## Décision

1. **Argo CD** déploie la plateforme selon le modèle GitOps : il est installé dans le cluster, surveille le dépôt et aligne le cluster sur les manifestes de `main`, avec synchronisation automatique, `prune` et `selfHeal`.
2. **Argo CD Image Updater**, méthode `git` **en mode pull request**, détecte les nouvelles images publiées et ouvre une pull request qui met à jour leur tag dans le `kustomization.yaml` concerné. La pull request suit le circuit habituel : CI, Quality Gate, relecture, fusion par un humain. Argo CD déploie ensuite la nouvelle version.
3. Image Updater accède à GitHub avec un **identifiant à portée minimale**, limité au dépôt et aux droits *Contents* et *Pull requests*, avec vérification TLS activée. Le prototype utilise un jeton personnel à durée courte. En production, ce sera une **GitHub App** dédiée.

## Justification

Décision prise à l'issue de l'[expérimentation en bac à sable](../2-realisation/experimentation-argocd.md) :

- Argo CD s'installe en moins de 3 minutes, consomme environ 140 Mo au repos, déploie un changement de Git en 5 à 70 s et annule toute modification manuelle du cluster en une seconde.
- Image Updater en mode pull request a ouvert la pull request de lui-même, sans doublon. Il n'a rien déployé avant la fusion, puis la nouvelle version a été déployée 68 s après celle-ci, avec Git et le cluster alignés.

## Alternatives écartées

| Alternative | Motif du rejet |
| --- | --- |
| Déploiement poussé par la CI (`kubectl apply` depuis GitHub Actions) | Impossible vers un cluster local ; en production, donnerait à la CI un accès direct au cluster |
| Image Updater, méthode `argocd` | Testé : la version déployée n'est plus celle de Git, la divergence est invisible (statut *Synced*), le retour arrière par Git ne fonctionne plus |
| Image Updater, méthode `git` en push direct | Interdit par la protection de `main` |
| Dépôt de configuration séparé, mis à jour par la CI | Un second dépôt à protéger et un jeton d'écriture dans la CI, sans bénéfice pour une équipe de cette taille |

## Conséquences

- **Deux pull requests par mise en production** : celle du code, puis celle de la nouvelle image ouverte par Image Updater. La seconde sert de point de validation du déploiement : on peut fusionner le code sans déployer immédiatement.
- **Le pipeline ne se relance pas au push sur `main` quand seuls `k8s/` ou la doc changent.** Sinon, fusionner la pull request d'Image Updater reconstruisait des images identiques sous un nouveau tag, et Image Updater ouvrait aussitôt une nouvelle pull request, en boucle. Constaté le 28/12/2026, corrigé par un filtre `paths-ignore` dans `pipeline.yml`.
- **Les manifestes Kubernetes vivent dans ce dépôt**, dans un dossier `k8s/` organisé avec Kustomize, puisque Image Updater écrit le tag dans un `kustomization.yaml`.
- **Les images doivent être étiquetées de façon ordonnable** pour qu'Image Updater identifie la plus récente. Décidé avec la publication des images (17/12/2026) : tags `sha-<commit>` et stratégie `newest-build`, qui retient l'image construite le plus récemment. Le tag garde le lien exact avec le commit, sans numéro de version à gérer à la main. Les images sont publiques sur ghcr.io (dépôt public, aucun secret dans les images) : ni Kubernetes ni Image Updater n'ont besoin d'identifiant pour le registre.
- **Le délai de détection dépend de l'interrogation de Git** tant qu'aucun webhook n'est possible (prototype local).
- **Les branches `image-updater-…` doivent être supprimées après fusion** : activer la suppression automatique des branches fusionnées dans les réglages du dépôt.
