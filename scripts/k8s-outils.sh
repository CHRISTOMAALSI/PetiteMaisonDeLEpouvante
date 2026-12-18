#!/bin/bash
# =============================================================================
# Installe les outils du cluster (une seule fois, relançable sans risque) :
#   - cert-manager : certificats HTTPS des Ingress ;
#   - opérateur Strimzi : déploie et administre Kafka à partir du YAML de k8s/kafka.
# Versions figées ici : une mise à jour est un changement tracé dans Git.
#
# Prérequis : helm, kubectl. Contexte Kubernetes : petitemaison-k8s (modifiable par
# KUBE_CONTEXT), pour ne jamais installer par erreur dans un autre cluster.
# =============================================================================
set -euo pipefail

RACINE=$(cd "$(dirname "$0")/.." && pwd)
CONTEXTE=${KUBE_CONTEXT:-petitemaison-k8s}
VERSION_CERT_MANAGER=v1.21.3
VERSION_STRIMZI=1.4.0

helm_() { helm --kube-context "$CONTEXTE" "$@"; }
kubectl --context "$CONTEXTE" apply -f "$RACINE/k8s/namespace.yaml" >/dev/null

echo "== Dépôts Helm"
helm repo add jetstack https://charts.jetstack.io >/dev/null
helm repo add strimzi https://strimzi.io/charts/ >/dev/null
helm repo update jetstack strimzi >/dev/null

echo "== cert-manager $VERSION_CERT_MANAGER"
helm_ upgrade --install cert-manager jetstack/cert-manager --version "$VERSION_CERT_MANAGER" \
  --namespace cert-manager --create-namespace \
  --values "$RACINE/k8s/outils/values-cert-manager.yaml" --wait --timeout 5m >/dev/null

echo "== Opérateur Strimzi $VERSION_STRIMZI"
helm_ upgrade --install strimzi strimzi/strimzi-kafka-operator --version "$VERSION_STRIMZI" \
  --namespace strimzi --create-namespace \
  --values "$RACINE/k8s/outils/values-strimzi.yaml" --wait --timeout 5m >/dev/null

kubectl --context "$CONTEXTE" get pods -n cert-manager
kubectl --context "$CONTEXTE" get pods -n strimzi
echo
echo "Ensuite : ./scripts/k8s-secrets.sh"
