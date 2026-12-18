# Déploiement Kubernetes (Minikube)

L'application tourne dans un vrai cluster Kubernetes local (Minikube), à partir des manifestes de ce dossier, assemblés avec Kustomize (intégré à `kubectl`). Ce sont les **mêmes images** que celles de Docker Compose, publiées par la CI sur ghcr.io : seules les adresses changent, par des `ConfigMap`.

## Contenu

| Dossier | Composant | Accès |
| --- | --- | --- |
| `namespace.yaml` | Espace de noms `petitemaison`, Pod Security « restricted » | |
| `certificats/` | Autorité de certification de cert-manager (`ClusterIssuer`) | |
| `postgres/` | PostgreSQL 16 : une base et un utilisateur par composant, volume persistant | interne : `postgres:5432` |
| `kafka/` | Kafka 4 (opérateur Strimzi), 1 nœud KRaft, topic `troc.annonces` | interne : `petitemaison-kafka-bootstrap:9092` |
| `keycloak/` | Keycloak 26 en mode production, realm du cluster | https://auth.petitemaison.local (pages de connexion uniquement) |
| `troc/`, `notifications/` | Services métier, 2 exemplaires chacun | internes : `troc:8081`, `notifications:8082` (pas d'Ingress) |
| `gateway/` | Gateway, 2 exemplaires | https://api.petitemaison.local/api (seul `/api` est publié) |
| `frontend/` | Front Angular (nginx), 2 exemplaires | https://petitemaison.local |
| `outils/` | Réglages Helm de cert-manager, Strimzi et Argo CD | |
| `argocd/` | Application Argo CD et règle d'Image Updater (hors de `kustomization.yaml` : Argo CD ne se gère pas lui-même) | https://argocd.petitemaison.local |

La version déployée des images est fixée à un seul endroit : la section `images` de [kustomization.yaml](kustomization.yaml). Le tag est `sha-<commit>`, jamais `latest`.

**Sécurité des pods.** L'espace de noms applique le niveau « restricted » : Kubernetes refuse tout pod qui tournerait en root ou avec des capacités Linux. Chaque conteneur tourne avec un utilisateur non root, sans capacité, sans élévation de privilèges, avec un système de fichiers en lecture seule (sauf Keycloak, qui construit sa configuration au premier lancement), des limites de mémoire et des sondes de santé sur le port technique. Aucun pod ne reçoit de jeton d'accès à l'API Kubernetes.

**Secrets.** Ils ne sont jamais dans le dépôt : `scripts/k8s-secrets.sh` génère les mots de passe directement dans le cluster.

**Realm Keycloak.** `keycloak/realm-petitemaison.json` est une copie du realm de développement **sans les comptes de démonstration ni le client `petitemaison-dev`** (qui accepte les mots de passe en direct), avec les adresses HTTPS. Les comptes sont créés par `scripts/k8s-comptes-demo.sh`, avec des mots de passe aléatoires. Si le realm de développement change, régénérer la copie :

```bash
jq --indent 2 'del(.users)
  | .clients |= map(select(.clientId != "petitemaison-dev"))
  | .clients |= map(if .clientId == "petitemaison-front" then
        .redirectUris = ["https://petitemaison.local/*"] | .webOrigins = ["https://petitemaison.local"]
      | .rootUrl = "https://petitemaison.local"
      | .attributes["post.logout.redirect.uris"] = "https://petitemaison.local/*"
    else . end)' keycloak/realm-petitemaison.json > k8s/keycloak/realm-petitemaison.json
```

## Prérequis

Docker, minikube 1.39, kubectl 1.37, helm 4, mkcert, openssl, jq, curl. Le cluster utilise 6 CPU et 12 Go de mémoire.

**HTTPS.** Les certificats sont émis par cert-manager et signés par l'autorité locale de [mkcert](https://github.com/FiloSottile/mkcert), à faire reconnaître par le navigateur une seule fois : `sudo apt install mkcert libnss3-tools`, puis `mkcert -install`, puis redémarrer le navigateur. En production, un émetteur Let's Encrypt remplacerait l'autorité locale, sans changer les Ingress.

## Démarrage

```bash
# 1. Créer le cluster (une seule fois). Profil dédié : « petitemaison » est déjà le nom
#    du réseau Docker Compose du socle.
minikube start -p petitemaison-k8s --driver=docker --cpus=6 --memory=12g \
  --kubernetes-version=v1.37.0 --addons=ingress,metrics-server

# 2. Outils du cluster : cert-manager et opérateur Strimzi (une seule fois, relançable)
./scripts/k8s-outils.sh

# 3. Secrets (relançable : un secret existant est conservé)
./scripts/k8s-secrets.sh

# 4. Premier déploiement à la main (ensuite, c'est Argo CD qui déploie : étape 7)
kubectl --context petitemaison-k8s apply -k k8s/
kubectl --context petitemaison-k8s -n petitemaison get pods -w

# 5. Comptes de démonstration : noter les mots de passe affichés
./scripts/k8s-comptes-demo.sh

# 6. Noms d'hôtes (une seule fois, avec sudo)
echo "$(minikube -p petitemaison-k8s ip) petitemaison.local api.petitemaison.local auth.petitemaison.local argocd.petitemaison.local" \
  | sudo tee -a /etc/hosts
```

Puis ouvrir https://petitemaison.local.

## Déploiement continu : Argo CD et Image Updater

Décision : [ADR 001](../docs/decisions/001-deploiement-argocd-image-updater.md). Argo CD aligne le cluster sur le dossier `k8s/` de la branche `main`, toutes les 60 secondes (pas de webhook possible vers un Minikube local). Il annule toute modification faite à la main dans le cluster et supprime ce qui a été retiré de Git. Les secrets, créés hors de Git, ne sont pas concernés.

```bash
# 7. Argo CD et Image Updater (une seule fois). Le script demande un jeton GitHub
#    « fine-grained » : ce dépôt seulement, droits Contents et Pull requests
#    (lecture/écriture), durée courte. Il n'est ni affiché ni enregistré ailleurs.
./scripts/k8s-argocd.sh
```

Le circuit d'une mise en production :

1. Une pull request de code est fusionnée dans `main` ; la CI publie les images `sha-<commit>` sur ghcr.io.
2. Image Updater détecte les nouvelles images (stratégie `newest-build`) et ouvre une pull request qui met à jour leurs tags dans [kustomization.yaml](kustomization.yaml).
3. Après la CI, un humain fusionne cette pull request : Argo CD déploie la nouvelle version.
4. Retour arrière : `git revert` de la pull request d'Image Updater.

Les images doivent être **publiques** sur ghcr.io (réglage de chaque paquet, une seule fois). Penser à supprimer les branches `image-updater-…` après fusion (suppression automatique activable dans les réglages du dépôt).

## Arrêter, reprendre, supprimer

```bash
minikube -p petitemaison-k8s stop     # libère la mémoire ; les données sont conservées
minikube -p petitemaison-k8s start    # reprend là où on en était
minikube -p petitemaison-k8s delete   # supprime tout (cluster, données, secrets)
```
