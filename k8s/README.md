# Déploiement Kubernetes (Minikube)

L'application tourne dans un vrai cluster Kubernetes local (Minikube), à partir des manifestes de ce dossier, assemblés avec Kustomize (intégré à `kubectl`). Ce sont les **mêmes images** que celles de Docker Compose, publiées par la CI sur ghcr.io : seules les adresses changent, par des `ConfigMap`.

## Contenu

| Dossier | Composant | Accès |
| --- | --- | --- |
| `namespace.yaml` | Espace de noms `petitemaison`, Pod Security « restricted » | |
| `certificats/` | Autorité de certification de cert-manager (`ClusterIssuer`) | |
| `postgres/` | PostgreSQL 16 : une base et un utilisateur par composant, volume persistant | interne : `postgres:5432` |
| `kafka/` | Kafka 4 (opérateur Strimzi), 1 nœud KRaft, topics `troc.annonces`, `commandes.commandes`, `catalogue.stock` | interne : `petitemaison-kafka-bootstrap:9092` |
| `keycloak/` | Keycloak 26 en mode production, realm du cluster | https://auth.petitemaison.local (pages de connexion uniquement) |
| `troc/`, `notifications/`, `catalogue/`, `commandes/` | Services métier, 2 exemplaires chacun | internes : `troc:8081`, `notifications:8082`, `catalogue:8083`, `commandes:8084` (pas d'Ingress) |
| `gateway/` | Gateway, 2 exemplaires | https://api.petitemaison.local/api (seul `/api` est publié) |
| `frontend/` | Front Angular (nginx), 2 exemplaires | https://petitemaison.local |
| `outils/` | Réglages Helm de cert-manager, Strimzi, Argo CD et des outils de supervision | |
| `argocd/` | Applications Argo CD (application, supervision) et règle d'Image Updater (hors de `kustomization.yaml` : Argo CD ne se gère pas lui-même) | https://argocd.petitemaison.local |
| `supervision/` | Collecte des métriques, alertes et tableau de bord du projet (espace de noms `supervision`, déployé par sa propre application Argo CD) | https://grafana.petitemaison.local |

La version déployée des images est fixée à un seul endroit : la section `images` de [kustomization.yaml](kustomization.yaml). Le tag est `sha-<commit>`, jamais `latest`.

**Sécurité des pods.** L'espace de noms applique le niveau « restricted » : Kubernetes refuse tout pod qui tournerait en root ou avec des capacités Linux. Chaque conteneur tourne avec un utilisateur non root, sans capacité, sans élévation de privilèges, avec un système de fichiers en lecture seule (sauf Keycloak, qui construit sa configuration au premier lancement), des limites de mémoire et des sondes de santé sur le port technique. Aucun pod ne reçoit de jeton d'accès à l'API Kubernetes.

**Secrets.** Ils ne sont jamais dans le dépôt : `scripts/k8s-secrets.sh` génère les mots de passe directement dans le cluster.

**Realm Keycloak.** `keycloak/realm-petitemaison.json` est une copie du realm de développement **sans les comptes de démonstration ni le client `petitemaison-dev`** (qui accepte les mots de passe en direct), avec les adresses HTTPS. Les comptes sont créés par `scripts/k8s-comptes-demo.sh`, avec des mots de passe aléatoires. Dans le realm de développement comme dans celui du cluster, le client `admin-cli` que Keycloak crée d'office n'accepte pas de mot de passe en direct, et l'Ingress ne publie que le realm `petitemaison` : le realm `master` de l'administrateur n'est pas joignable de l'extérieur. Si le realm de développement change, régénérer la copie :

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
echo "$(minikube -p petitemaison-k8s ip) petitemaison.local api.petitemaison.local auth.petitemaison.local argocd.petitemaison.local grafana.petitemaison.local" \
  | sudo tee -a /etc/hosts
```

Puis ouvrir https://petitemaison.local.

### Cluster créé avant l'incrément 2 (boutique)

Le volume de PostgreSQL et le realm existent déjà : leurs scripts d'initialisation ne repassent pas. Avant de déployer catalogue et commandes, une seule fois : ajouter `CATALOGUE_DB_PASSWORD` et `COMMANDES_DB_PASSWORD` (aléatoires) au secret `postgres-identifiants`, créer les bases et utilisateurs `catalogue` et `commandes` (comme dans `postgres/01-bases.sh`), créer le rôle `GESTIONNAIRE` dans le realm, puis relancer `./scripts/k8s-comptes-demo.sh` (crée le compte `gestionnaire`). Les topics sont créés par Strimzi.

### Cluster créé avant le thème des pages de connexion

Le thème `petitemaison` (dossier `keycloak/theme-petitemaison/`, monté par la ConfigMap `keycloak-theme`) est déclaré dans le realm (`loginTheme`), mais le realm existant n'est pas réimporté. Une seule fois, après le déploiement :

```bash
kubectl --context petitemaison-k8s -n petitemaison exec deploy/keycloak -c keycloak -- sh -c \
  '/opt/keycloak/bin/kcadm.sh update realms/petitemaison -s loginTheme=petitemaison --no-config \
   --server http://localhost:8080 --realm master --user "$KC_BOOTSTRAP_ADMIN_USERNAME" --password "$KC_BOOTSTRAP_ADMIN_PASSWORD"'
```

Le même dossier est monté par Docker Compose pour l'environnement local.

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

Les images doivent être **publiques** sur ghcr.io (réglage de chaque paquet, une seule fois, après sa première publication). Avant cette première publication, `catalogue` et `commandes` n'ont pas encore de tag `sha-…` dans `kustomization.yaml` : leurs pods prennent l'image `latest`, puis Image Updater fixe leur tag par pull request. Penser à supprimer les branches `image-updater-…` après fusion (suppression automatique activable dans les réglages du dépôt).

## Supervision : métriques, journaux, alertes

```bash
# 8. Prometheus, Alertmanager, Grafana, Loki et Alloy (une seule fois, relançable),
#    puis l'application Argo CD « petitemaison-supervision »
./scripts/k8s-supervision.sh
```

| Outil | Rôle |
| --- | --- |
| Prometheus (kube-prometheus-stack) | Collecte les métriques toutes les 15 s, les garde 7 jours, évalue les alertes |
| Alertmanager | Regroupe les alertes déclenchées |
| Grafana | Tableaux de bord, seul outil publié (https://grafana.petitemaison.local, compte administrateur dans le secret `supervision/grafana-admin`, sans accès anonyme) |
| Loki et Alloy | Alloy lit les journaux de tous les pods, Loki les stocke 7 jours |

Le dossier `supervision/` est la partie propre au projet, gérée par Argo CD comme le reste :

- **Collecte** (`collecte.yaml`) : les services (`/actuator/prometheus`), Keycloak (`/metrics`), Kafka (exportateur Strimzi : décalage des abonnés) et cert-manager (expiration des certificats). Les métriques sont lues sur le port technique, jamais publié.
- **Tableau de bord** « Vue d'ensemble » (dossier « La Petite Maison de l'Épouvante » dans Grafana) : disponibilité, trafic et temps de réponse (indicateur I4), sécurité, événements Kafka, ressources, avertissements et erreurs des journaux. Il est généré dans `tableaux-de-bord/vue-ensemble.json`.
- **Alertes** (`alertes.yaml`) :

| Alerte | Se déclenche quand | Vérifiée en provoquant |
| --- | --- | --- |
| ServiceIndisponible / ServiceDegrade | Aucun exemplaire prêt (1 min) / pas tous (5 min) | |
| RedemarragesEnBoucle | Plus de 3 redémarrages en 15 min | |
| MemoireJvmSaturee | Tas JVM à plus de 90 % (10 min) | |
| TauxErreursEleve | Plus de 1 % de réponses 5xx (seuil I4, 5 min) | |
| ReponsesLentes | p95 au-dessus de 500 ms (seuil I4, 5 min) | Lenteur pendant la coupure de Kafka |
| OutboxBloquee | Des événements d'un service (troc, commandes ou catalogue) attendent et plus rien n'arrive sur son topic depuis 2 min | Kafka rendu injoignable pour troc |
| AbonneEnRetard | Un abonné Kafka a des messages non lus depuis 5 min | |
| MessagesInvalidesIgnores | Un message illisible a été ignoré par un abonné (notifications, catalogue ou commandes) | Message invalide envoyé sur `troc.annonces` |
| LimitationDebitSollicitee | Plus de 30 réponses 429 par minute (5 min) | Rafale de requêtes sur la gateway |
| EchecsConnexionNombreux | Plus de 10 connexions échouées en 5 min (force brute) | Tentatives avec de faux identifiants |
| CertificatBientotExpire | Un certificat expire dans moins de 7 jours | |

**Limite du prototype.** Les alertes sont visibles dans Grafana (menu Alerting) et Alertmanager, mais **aucun canal de notification** (courriel, messagerie) n'est branché : en production, Alertmanager préviendrait l'astreinte.

Consulter Prometheus ou Alertmanager (non publiés) :

```bash
kubectl --context petitemaison-k8s -n supervision port-forward svc/kube-prometheus-stack-prometheus 9090
kubectl --context petitemaison-k8s -n supervision port-forward svc/kube-prometheus-stack-alertmanager 9093
```

## Arrêter, reprendre, supprimer

```bash
minikube -p petitemaison-k8s stop     # libère la mémoire ; les données sont conservées
minikube -p petitemaison-k8s start    # reprend là où on en était
minikube -p petitemaison-k8s delete   # supprime tout (cluster, données, secrets)
```
