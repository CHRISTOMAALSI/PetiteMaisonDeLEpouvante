#!/bin/bash
# =============================================================================
# Installe le déploiement continu (une seule fois, relançable) :
#   - Argo CD : aligne le cluster sur le dossier k8s/ de la branche main ;
#   - Argo CD Image Updater : ouvre une pull request quand une nouvelle image est publiée.
# Décision et justification : docs/decisions/001-deploiement-argocd-image-updater.md
#
# Image Updater a besoin d'un jeton GitHub à portée minimale (fine-grained token limité
# à ce dépôt, droits Contents et Pull requests en lecture/écriture, durée courte).
# Il est demandé sans affichage ni historique, et rangé dans le secret argocd/git-creds.
#
# Prérequis : helm, kubectl, scripts/k8s-outils.sh déjà lancé. Contexte : petitemaison-k8s.
# =============================================================================
set -euo pipefail

RACINE=$(cd "$(dirname "$0")/.." && pwd)
CONTEXTE=${KUBE_CONTEXT:-petitemaison-k8s}
VERSION_ARGOCD=10.20.12          # Argo CD v3.6.6
VERSION_IMAGE_UPDATER=1.5.3      # Image Updater v1.5.1
COMPTE_GITHUB=${COMPTE_GITHUB:-CHRISTOMAALSI}
k() { kubectl --context "$CONTEXTE" "$@"; }
helm_() { helm --kube-context "$CONTEXTE" "$@"; }

echo "== Dépôt Helm"
helm repo add argo https://argoproj.github.io/argo-helm >/dev/null
helm repo update argo >/dev/null

echo "== Argo CD (chart $VERSION_ARGOCD)"
helm_ upgrade --install argocd argo/argo-cd --version "$VERSION_ARGOCD" \
  --namespace argocd --create-namespace \
  --values "$RACINE/k8s/outils/values-argocd.yaml" --wait --timeout 10m >/dev/null

echo "== Argo CD Image Updater (chart $VERSION_IMAGE_UPDATER)"
helm_ upgrade --install argocd-image-updater argo/argocd-image-updater --version "$VERSION_IMAGE_UPDATER" \
  --namespace argocd --wait --timeout 5m >/dev/null

echo "== Jeton GitHub d'Image Updater"
if k -n argocd get secret git-creds >/dev/null 2>&1; then
  echo "  = argocd/git-creds existe déjà : conservé"
else
  read -r -s -p "  Jeton GitHub (fine-grained, ce dépôt, Contents + Pull requests) : " JETON; echo
  # insecure=false : vérification TLS explicitement activée (désactivée par défaut pour
  # ce type d'identifiant, voir l'expérimentation)
  k -n argocd create secret generic git-creds \
    --from-literal=username="$COMPTE_GITHUB" \
    --from-literal=password="$JETON" \
    --from-literal=insecure=false >/dev/null
  unset JETON
  echo "  + argocd/git-creds créé"
fi

echo "== Application et règle de mise à jour des images"
k apply -f "$RACINE/k8s/argocd/application.yaml" -f "$RACINE/k8s/argocd/imageupdater.yaml"

echo
echo "Interface : https://argocd.petitemaison.local (compte admin, mot de passe initial :)"
echo "  kubectl --context $CONTEXTE -n argocd get secret argocd-initial-admin-secret -o jsonpath='{.data.password}' | base64 -d; echo"
