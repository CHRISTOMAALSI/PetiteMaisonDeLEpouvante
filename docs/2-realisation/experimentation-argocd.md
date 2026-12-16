# Expérimentation en bac à sable : déploiement continu avec Argo CD

## 1. Objectif

La chaîne CI/CD retenue repose sur un déploiement **GitOps** : Argo CD, installé dans le cluster, aligne le cluster sur l'état décrit dans Git (voir [Cycle DevSecOps et CI/CD](../1-processus/devsecops-cicd.md)). Avant de construire la plateforme sur cette technologie, l'expérimentation devait répondre à deux questions :

1. **Argo CD convient-il** pour déployer la plateforme sur un cluster Minikube : installation, ressources consommées, délai de déploiement, comportement face à une modification manuelle, retour arrière ?
2. **Comment une nouvelle version d'image déclenche-t-elle un déploiement**, sachant que la branche `main` est protégée (pull request et contrôles obligatoires) ? Trois solutions étaient candidates :
   - Argo CD Image Updater, méthode `argocd` (mise à jour directe de l'application dans le cluster) ;
   - Argo CD Image Updater, méthode `git` (écriture du nouveau tag dans Git, directement ou par pull request) ;
   - un dépôt de configuration séparé, mis à jour par la CI.

## 2. Environnement de test

Le bac à sable est un **cluster Minikube dédié** (profil `sandbox-argocd`), distinct de tout autre cluster, créé pour l'expérimentation et supprimé à la fin.

| Élément | Version ou valeur |
| --- | --- |
| Poste | Ubuntu, 8 cœurs, 31 Go de RAM |
| Minikube | 1.39.0, pilote Docker, profil `sandbox-argocd` : 4 CPU, 6 Go, Kubernetes 1.37.0, modules `ingress` et `metrics-server` |
| Helm | 4.3.2 |
| Argo CD | Chart `argo/argo-cd` 10.20.12 (Argo CD **v3.6.6**) |
| Argo CD Image Updater | Chart `argo/argocd-image-updater` 1.5.3 (Image Updater **v1.5.1**) |
| Application de démonstration | `ghcr.io/stefanprodan/podinfo`, qui affiche son numéro de version. Versions 6.5.0 à 6.5.4 disponibles dans le registre |
| Dépôt surveillé | Ce dépôt, branche `sandbox/argocd`, dossier `experimentations/argocd/app-demo` |

Une application de démonstration a été utilisée plutôt que les services du projet : l'expérimentation porte sur la plateforme de déploiement, elle doit être isolée du code métier et pouvoir être menée avant lui.

### Configuration retenue

- Argo CD est installé avec une configuration minimale ([values-argocd.yaml](../../experimentations/argocd/values-argocd.yaml)) : pas de fournisseur d'identité externe (Dex), pas de notifications, et un **intervalle d'interrogation de Git réduit à 60 s** (180 s par défaut).
- L'application ([application-demo.yaml](../../experimentations/argocd/application-demo.yaml)) est en synchronisation automatique, avec `prune` (ce qui disparaît de Git disparaît du cluster) et `selfHeal` (toute modification manuelle du cluster est annulée).

```mermaid
flowchart LR
    gh[("GitHub<br/>branche sandbox/argocd")]
    reg[("ghcr.io<br/>podinfo 6.5.x")]
    subgraph mk ["Minikube : profil sandbox-argocd"]
        argo["Argo CD"]
        iu["Image Updater"]
        app["podinfo<br/>namespace demo"]
    end
    argo -- "interroge toutes les 60 s" --> gh
    argo -- "déploie" --> app
    iu -- "liste les versions" --> reg
    iu -. "T3.1 : modifie l'Application" .-> argo
    iu -. "T3.2 : ouvre une pull request" .-> gh
```

## 3. Étapes pour reproduire

Les fichiers se trouvent dans [experimentations/argocd/](../../experimentations/argocd/). Les commandes sont lancées depuis ce dossier.

```bash
# 1. Cluster dédié
minikube start -p sandbox-argocd --driver=docker --cpus=4 --memory=6g --addons=ingress
minikube -p sandbox-argocd addons enable metrics-server

# 2. Argo CD (T1)
helm repo add argo https://argoproj.github.io/argo-helm
helm install argocd argo/argo-cd --version 10.20.12 \
  -n argocd --create-namespace -f values-argocd.yaml --wait
kubectl -n argocd port-forward svc/argocd-server 8085:80     # interface : http://localhost:8085
kubectl -n argocd get secret argocd-initial-admin-secret \
  -o jsonpath="{.data.password}" | base64 -d                  # mot de passe du compte admin

# 3. Application de démonstration (T2)
#    La branche surveillée (targetRevision) doit exister sur le dépôt distant
kubectl apply -f application-demo.yaml
#    Puis : modifier replicas dans app-demo/deployment.yaml, commit, push (T2.2) ;
#    kubectl -n demo scale deploy podinfo --replicas=5 (T2.3) ; git revert, push (T2.4)

# 4. Image Updater (T3)
helm install argocd-image-updater argo/argocd-image-updater --version 1.5.3 -n argocd --wait
kubectl apply -f imageupdater-argocd.yaml                    # T3.1, méthode argocd
kubectl -n argocd delete imageupdater demo                    # fin de T3.1
kubectl -n argocd patch application demo --type json \
  -p '[{"op":"remove","path":"/spec/source/kustomize"}]'      # retrait de la surcharge

#    T3.2 : jeton GitHub à portée limitée, saisi sans affichage ni historique
read -s -p "Jeton GitHub : " GH_TOKEN; echo
kubectl -n argocd create secret generic git-creds \
  --from-literal=username=<compte-github> \
  --from-literal=password="$GH_TOKEN" \
  --from-literal=insecure=false
unset GH_TOKEN
kubectl apply -f imageupdater-git-pr.yaml                    # T3.2, méthode git + pull request

# 5. Nettoyage
minikube delete -p sandbox-argocd
#    puis révoquer le jeton GitHub et supprimer la branche image-updater-… créée sur GitHub
```

Le jeton GitHub utilisé en T3.2 est un *fine-grained personal access token* limité au seul dépôt, avec les droits **Contents** et **Pull requests** en lecture et écriture, et une durée de validité de 7 jours. Il a été révoqué à la fin de l'expérimentation.

## 4. Résultats

### T1 : installation

| Mesure | Résultat |
| --- | --- |
| Création du cluster | 2 min 17 s |
| Installation d'Argo CD | 2 min 24 s, dont environ 2 min pour la tâche d'initialisation `argocd-redis-secret-init` |
| Composants | 5 pods : `application-controller`, `applicationset-controller`, `repo-server`, `server`, `redis` |
| Mémoire au repos | **≈ 140 Mo** pour l'ensemble (de 4 Mo pour Redis à 48 Mo pour le serveur), CPU négligeable |
| Accès | API `/api/version` → `v3.6.6`, connexion admin réussie (HTTP 200) |
| Installation d'Image Updater | 66 s, 1 pod |

Argo CD est léger : son empreinte est négligeable par rapport à celle de la plateforme qu'il déploiera (Kafka, Keycloak, PostgreSQL).

### T2 : fonctionnement GitOps

| Test | Action | Résultat |
| --- | --- | --- |
| T2.1 | Déclaration de l'application | `podinfo` 6.5.0 déployée, *Synced / Healthy* en **55 s** (première lecture du dépôt et téléchargement de l'image) |
| T2.2 | Passage de 1 à 2 réplicas dans Git, puis push | 2 pods prêts **5 s** après l'arrivée du push sur GitHub |
| T2.3 | Modification manuelle du cluster : `kubectl scale --replicas=5` | Annulée en **≈ 1 s**, retour à 2 réplicas (*self-heal*) |
| T2.4 | `git revert` du commit T2.2, puis push | Retour à 1 réplica **70 s** après le push |

**Analyse :**

- **Le délai entre un push et le déploiement varie de 5 à 70 s.** Argo CD interroge Git périodiquement (toutes les 60 s, plus une légère variation aléatoire) : le délai dépend du moment où le push tombe dans ce cycle. Un webhook GitHub rendrait la détection immédiate, mais GitHub ne peut pas joindre un cluster local.
- **Une modification manuelle est annulée quasi instantanément**, contrairement à un changement dans Git. Argo CD observe en continu les ressources du cluster, alors qu'il n'interroge Git que périodiquement. Une modification manuelle de la production, par erreur ou par malveillance, ne survit pas : **Git est la seule source de vérité**.
- **Le retour arrière se fait par Git** (`git revert`) : il est tracé (qui, quand, pourquoi) et ne demande aucun accès au cluster.

### T3.1 : Image Updater, méthode `argocd`

Règle appliquée ([imageupdater-argocd.yaml](../../experimentations/argocd/imageupdater-argocd.yaml)) : stratégie `semver`, versions autorisées `6.5.x`.

| Observation | Résultat |
| --- | --- |
| Détection de la version la plus récente | 6.5.0 → **6.5.4**, appliquée en ≈ 4 s |
| Version réellement déployée | 6.5.4 (confirmée par l'application) |
| Version indiquée dans Git | **6.5.0** |
| Statut affiché par Argo CD | *Synced*, alors que le cluster ne correspond plus à Git |

La nouvelle version n'est pas écrite dans Git : elle est stockée comme **surcharge** dans l'objet Application du cluster (`spec.source.kustomize.images`).

**T3.1b, contre-épreuve.** La version 6.5.2 a ensuite été imposée dans Git. Argo CD a bien lu le commit (10 s après le push), mais 2 min 30 plus tard :

| Git | Surcharge d'Image Updater | Version déployée | Statut |
| --- | --- | --- | --- |
| 6.5.2 | 6.5.4 | **6.5.4** | *Synced / Healthy* |

**La surcharge l'emporte sur Git, et la divergence est invisible.** Après suppression de la règle et de la surcharge, le cluster est revenu à la version de Git en 2 s.

### T3.2 : Image Updater, méthode `git` en mode pull request

Règle appliquée ([imageupdater-git-pr.yaml](../../experimentations/argocd/imageupdater-git-pr.yaml)) : mêmes critères de version, écriture dans `kustomization.yaml`, par pull request vers la branche surveillée.

| Étape | Résultat |
| --- | --- |
| Détection | 6.5.2 → 6.5.4 |
| Écriture | Push du nouveau tag sur une branche dédiée `image-updater-<empreinte>`, puis **ouverture automatique de la pull request #3** |
| Contenu de la pull request | 3 lignes ajoutées à `kustomization.yaml` (`images: newTag: 6.5.4`) : facile à relire |
| Cycles suivants | « *open PR already exists, skipping* » : aucune pull request en double |
| Cluster avant la fusion | **Reste en 6.5.2**, aucune surcharge dans l'Application |
| Fusion de la pull request par un humain | 6.5.4 déployée **68 s** après la fusion, Git et cluster alignés, *Synced / Healthy* |

Le nouveau tag passe par Git et par le circuit de validation : **le robot propose, la CI vérifie, un humain décide**. Sur `main`, la pull request ne pourrait être fusionnée qu'après la réussite des contrôles obligatoires (CI, Quality Gate).

### T4 : dépôt de configuration séparé

T4 a été traité par analyse plutôt que par un test pratique. Côté Argo CD, ce modèle repose sur le même mécanisme qu'un commit qui modifie un tag, déjà mesuré en T2.2, T2.4 et à la fin de T3.2 (déploiement en 5 à 70 s, sans échec). Ce qui le distingue relève de l'organisation et de la sécurité :

| Critère | Image Updater + pull request, même dépôt | Dépôt de configuration séparé |
| --- | --- | --- |
| Nombre de dépôts | 1 | 2 |
| Détenteur du droit d'écriture | Image Updater, **dans le cluster**, uniquement par pull request | **La CI GitHub**, qui doit détenir un jeton d'écriture sur le second dépôt |
| Conséquence d'une compromission de la CI | Pas de droit de déploiement | L'attaquant peut modifier ce qui est déployé |
| Validation avant déploiement | Pull request, CI et Quality Gate déjà en place | Protection du second dépôt à mettre en place et à maintenir |
| Complexité pour l'équipe | Faible | Deux circuits de revue |

Ce modèle se justifie dans une grande organisation (équipes plateforme et applicatives distinctes, nombreux environnements). Pour une équipe de 3 à 6 personnes, il ajoute un dépôt et un jeton d'écriture dans la CI sans bénéfice mesurable.

## 5. Difficultés rencontrées

| Difficulté | Résolution ou enseignement |
| --- | --- |
| **Rupture de configuration dans Image Updater 1.0** : la configuration par annotations sur l'Application, présentée dans la plupart des tutoriels, est remplacée par une ressource dédiée `ImageUpdater` | Configuration écrite à partir du schéma de la ressource (`kubectl explain imageupdater.spec`) et de la documentation de la version installée |
| **Vérification TLS désactivée par défaut** pour les identifiants Git de type identifiant et mot de passe (indiqué dans la documentation officielle) | Activée explicitement (`insecure=false` dans le secret). Point de vigilance pour la production |
| **Message de journal trompeur** en mode pull request : « *Successfully updated the live application spec* », alors que rien n'est déployé avant la fusion | Vérification de l'état réel du cluster plutôt que des journaux |
| **Délai de détection variable** (5 à 70 s), lié à l'interrogation périodique de Git | Intervalle réduit à 60 s. Webhook à mettre en place sur un cluster joignable depuis Internet |
| **Statut *Synced* malgré une divergence Git / cluster** avec la méthode `argocd` | Méthode rejetée (voir la conclusion) |
| **Branche `image-updater-…` laissée sur GitHub** après la fusion | Suppression manuelle. À automatiser (suppression des branches après fusion dans les réglages du dépôt) |
| **Initialisation lente** d'Argo CD (≈ 2 min pour la tâche `redis-secret-init`) | Sans conséquence : coût unique à l'installation |

## 6. Limites

- **Cluster à un seul nœud** : la haute disponibilité d'Argo CD (plusieurs réplicas du contrôleur et du serveur, Redis en mode haute disponibilité) n'a pas été testée.
- **Pas de webhook** : les délais mesurés correspondent au mode interrogation. Ils seraient de quelques secondes avec un webhook.
- **Une seule application, un seul environnement** : la gestion de plusieurs environnements (recette, production) et la génération d'applications en série (ApplicationSet) n'ont pas été évaluées.
- **Jeton personnel** : la pull request est signée par le compte du propriétaire du jeton. Une **GitHub App** dédiée, recommandée en production, identifierait clairement le robot et éviterait un jeton lié à une personne.
- **Images publiques** : l'authentification d'Image Updater auprès d'un registre privé n'a pas été testée. Les images du projet, publiées sur ghcr.io, devront être publiques ou nécessiteront un secret d'accès au registre.
- **Stratégie de version** : l'expérimentation utilise le versionnage sémantique (`6.5.x`). Le projet devra choisir comment étiqueter ses images (numéro de version ou date de construction) et adapter la stratégie d'Image Updater en conséquence.

## 7. Conclusion

| Solution | Verdict | Motif |
| --- | --- | --- |
| Argo CD (déploiement GitOps) | **Adopté** | Léger, délai de déploiement inférieur à 70 s, annulation instantanée des modifications manuelles, retour arrière par Git |
| Image Updater, méthode `argocd` | **Rejeté** | Git n'est plus la source de vérité, divergence invisible, retour arrière par Git impossible (preuve T3.1b) |
| Image Updater, méthode `git` en push direct | **Rejeté** | Incompatible avec la protection de `main` (push direct interdit) |
| Image Updater, méthode `git` **en mode pull request** | **Adopté** | Git reste la source de vérité, compatible avec la protection des branches, validation humaine et CI avant tout déploiement |
| Dépôt de configuration séparé | **Écarté** | Un dépôt et un jeton d'écriture dans la CI en plus, sans bénéfice pour une équipe de cette taille |

La décision est consignée dans l'[ADR 001](../decisions/001-deploiement-argocd-image-updater.md).
