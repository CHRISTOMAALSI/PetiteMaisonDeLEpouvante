#!/bin/bash
# =============================================================================
# Installe les outils de supervision (une seule fois, relançable pour mettre à jour),
# dans l'espace de noms « supervision » :
#   - Prometheus, Alertmanager, Grafana (chart kube-prometheus-stack) ;
#   - Loki (journaux) et Alloy (collecte des journaux de tous les pods).
# Versions figées ici, réglages dans k8s/outils/values-*.yaml.
# Ce que Prometheus lit, les alertes et le tableau de bord de l'application sont dans
# k8s/supervision, déployés par Argo CD (Application « petitemaison-supervision »).
#
# Prérequis : helm, kubectl, openssl, scripts/k8s-outils.sh et k8s-argocd.sh déjà lancés.
# Contexte : petitemaison-k8s.
# =============================================================================
set -euo pipefail

RACINE=$(cd "$(dirname "$0")/.." && pwd)
CONTEXTE=${KUBE_CONTEXT:-petitemaison-k8s}
NS=supervision
VERSION_KUBE_PROMETHEUS_STACK=96.8.1
VERSION_LOKI=7.7.0
VERSION_ALLOY=1.17.0
k() { kubectl --context "$CONTEXTE" "$@"; }

k get namespace "$NS" >/dev/null 2>&1 || k create namespace "$NS" >/dev/null

echo "== Compte admin de Grafana (mot de passe aléatoire, jamais dans le dépôt)"
if k -n "$NS" get secret grafana-admin >/dev/null 2>&1; then
  echo "  = $NS/grafana-admin existe déjà : conservé"
else
  k -n "$NS" create secret generic grafana-admin --from-literal=utilisateur=admin \
    --from-literal=mot-de-passe="$(openssl rand -base64 32 | tr -dc 'A-Za-z0-9' | head -c 24)" >/dev/null
  echo "  + $NS/grafana-admin créé"
fi

echo "== Dépôts Helm"
helm repo add prometheus-community https://prometheus-community.github.io/helm-charts >/dev/null
helm repo add grafana https://grafana.github.io/helm-charts >/dev/null
helm repo update prometheus-community grafana >/dev/null

installer() { # nom chart version fichier-de-réglages
  echo "== $1 ($3)"
  helm --kube-context "$CONTEXTE" upgrade --install "$1" "$2" --version "$3" --namespace "$NS" \
    --values "$RACINE/k8s/outils/$4" --wait --timeout 10m >/dev/null
}
installer kube-prometheus-stack prometheus-community/kube-prometheus-stack \
  "$VERSION_KUBE_PROMETHEUS_STACK" values-kube-prometheus-stack.yaml
installer loki grafana/loki "$VERSION_LOKI" values-loki.yaml
installer alloy grafana/alloy "$VERSION_ALLOY" values-alloy.yaml

echo "== Configuration de la supervision de l'application (Argo CD)"
k apply -f "$RACINE/k8s/argocd/application-supervision.yaml"

k get pods -n "$NS"
echo
echo "Grafana : https://grafana.petitemaison.local (utilisateur admin), mot de passe :"
echo "  kubectl --context $CONTEXTE -n $NS get secret grafana-admin -o jsonpath='{.data.mot-de-passe}' | base64 -d; echo"
