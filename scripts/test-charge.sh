#!/bin/bash
# =============================================================================
# Lance un test de charge k6 contre le cluster (indicateur I4).
#
#   ./scripts/test-charge.sh            profil « charge » : 50 membres, environ 6 min
#   ./scripts/test-charge.sh montee     profil « montee » : 50 à 200 membres, environ 9 min
#   ./scripts/test-charge.sh rupture    profil « rupture » : débit croissant sans pause, 8 min
#   ./scripts/test-charge.sh exclusive  mise en vente d'une figurine exclusive : 200 membres
#                                       pour 50 exemplaires, environ 2 min 30
#   ./scripts/test-charge.sh charge --vus 3 --duration 30s   essai rapide (options k6)
#   MEMBRES=20 STOCK=5 ./scripts/test-charge.sh exclusive     mise en vente réduite
#
# k6 tourne dans un conteneur (rien à installer), branché sur le réseau Docker du
# cluster Minikube. Il fait confiance à l'autorité de certification locale (mkcert).
# Résultats (hors Git) dans tests/charge/resultats/ : détail en JSON, et rapport HTML
# du tableau de bord web de k6 (graphiques, à ouvrir dans un navigateur).
#
# Prérequis : docker, kubectl, minikube, mkcert ; comptes créés par
# scripts/k8s-comptes-charge.sh. Code de sortie non nul si un seuil I4 est dépassé.
# =============================================================================
set -euo pipefail

PROFIL=${1:-charge}
shift || true
[[ $PROFIL =~ ^(charge|montee|rupture|exclusive)$ ]] \
  || { echo "Profil inconnu : $PROFIL (charge, montee, rupture ou exclusive)"; exit 2; }
if [[ $PROFIL == exclusive ]]; then SCENARIO=figurine-exclusive.js; else SCENARIO=parcours.js; fi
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
RAPPORT=$PROFIL-$(date -u +%Y-%m-%d-%H-%M-%S).html  # UTC, comme le JSON écrit par k6

# Le mot de passe passe par l'environnement (-e sans valeur), jamais par la ligne de commande
docker run --rm \
  --network "$PROFIL_MINIKUBE" \
  --add-host "petitemaison.local:$IP" --add-host "api.petitemaison.local:$IP" \
  --add-host "auth.petitemaison.local:$IP" \
  -v "$(mkcert -CAROOT)/rootCA.pem:/autorite.pem:ro" -e SSL_CERT_FILE=/autorite.pem \
  -v "$RACINE/tests/charge:/tests:ro" -v "$RACINE/tests/charge/resultats:/resultats" \
  -u "$(id -u):$(id -g)" \
  -e MOT_DE_PASSE -e PROFIL="$PROFIL" -e MEMBRES -e STOCK \
  -e K6_WEB_DASHBOARD=true -e K6_WEB_DASHBOARD_PERIOD=2s -e K6_WEB_DASHBOARD_EXPORT="/resultats/$RAPPORT" \
  "$IMAGE_K6" run --quiet "$@" "/tests/$SCENARIO"
