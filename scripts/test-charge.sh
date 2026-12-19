#!/bin/bash
# =============================================================================
# Lance le test de charge k6 contre le cluster (indicateur I4).
#
#   ./scripts/test-charge.sh            profil « charge » : 50 membres, environ 6 min
#   ./scripts/test-charge.sh montee     profil « montee » : 50 à 200 membres, environ 9 min
#   ./scripts/test-charge.sh rupture    profil « rupture » : débit croissant sans pause, 8 min
#   ./scripts/test-charge.sh charge --vus 3 --duration 30s   essai rapide (options k6)
#
# k6 tourne dans un conteneur (rien à installer), branché sur le réseau Docker du
# cluster Minikube. Il fait confiance à l'autorité de certification locale (mkcert).
# Résultats détaillés : tests/charge/resultats/ (hors Git).
#
# Prérequis : docker, kubectl, minikube, mkcert ; comptes créés par
# scripts/k8s-comptes-charge.sh. Code de sortie non nul si un seuil I4 est dépassé.
# =============================================================================
set -euo pipefail

PROFIL=${1:-charge}
shift || true
[[ $PROFIL =~ ^(charge|montee|rupture)$ ]] || { echo "Profil inconnu : $PROFIL (charge, montee ou rupture)"; exit 2; }
CONTEXTE=${KUBE_CONTEXT:-petitemaison-k8s}
PROFIL_MINIKUBE=petitemaison-k8s
IMAGE_K6=mirror.gcr.io/grafana/k6:2.4.0
RACINE=$(cd "$(dirname "$0")/.." && pwd)

MOT_DE_PASSE=$(kubectl --context "$CONTEXTE" -n petitemaison get secret comptes-charge \
  -o jsonpath='{.data.mot-de-passe}' 2>/dev/null | base64 -d) || true
[[ -n $MOT_DE_PASSE ]] || { echo "Comptes de test absents : lancer ./scripts/k8s-comptes-charge.sh"; exit 1; }
export MOT_DE_PASSE

IP=$(minikube -p "$PROFIL_MINIKUBE" ip)
mkdir -p "$RACINE/tests/charge/resultats"

# Le mot de passe passe par l'environnement (-e sans valeur), jamais par la ligne de commande
docker run --rm \
  --network "$PROFIL_MINIKUBE" \
  --add-host "petitemaison.local:$IP" --add-host "api.petitemaison.local:$IP" \
  --add-host "auth.petitemaison.local:$IP" \
  -v "$(mkcert -CAROOT)/rootCA.pem:/autorite.pem:ro" -e SSL_CERT_FILE=/autorite.pem \
  -v "$RACINE/tests/charge:/tests:ro" -v "$RACINE/tests/charge/resultats:/resultats" \
  -u "$(id -u):$(id -g)" \
  -e MOT_DE_PASSE -e PROFIL="$PROFIL" \
  "$IMAGE_K6" run --quiet "$@" /tests/parcours.js
