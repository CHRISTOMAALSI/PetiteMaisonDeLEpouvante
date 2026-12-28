#!/bin/bash
# =============================================================================
# Crée les secrets du cluster, directement dans Kubernetes (jamais dans le dépôt) :
#   - postgres-identifiants : super-utilisateur PostgreSQL et un mot de passe par base ;
#   - keycloak-admin        : compte administrateur de Keycloak ;
#   - autorite-petitemaison : autorité de certification utilisée par cert-manager
#                             (celle de mkcert, reconnue par le navigateur du poste).
# Mots de passe aléatoires. Relançable : un secret existant n'est jamais modifié
# (changer un mot de passe de base existante demanderait aussi de le changer dans PostgreSQL).
#
# Prérequis : kubectl, openssl, mkcert (mkcert -install déjà fait). Contexte : petitemaison-k8s.
# =============================================================================
set -euo pipefail

RACINE=$(cd "$(dirname "$0")/.." && pwd)
CONTEXTE=${KUBE_CONTEXT:-petitemaison-k8s}
k() { kubectl --context "$CONTEXTE" "$@"; }
gen() { openssl rand -base64 32 | tr -dc 'A-Za-z0-9' | head -c 24; }

k apply -f "$RACINE/k8s/namespace.yaml" >/dev/null

creer() { # espace-de-noms nom arguments de « kubectl create secret »...
  local ns=$1 nom=$2; shift 2
  if k get secret "$nom" -n "$ns" >/dev/null 2>&1; then
    echo "  = $ns/$nom existe déjà : conservé"
  else
    k create secret "$@" "$nom" -n "$ns" >/dev/null
    echo "  + $ns/$nom créé"
  fi
}

echo "== Secrets de l'application"
creer petitemaison postgres-identifiants generic \
  --from-literal=POSTGRES_USER=postgres \
  --from-literal=POSTGRES_PASSWORD="$(gen)" \
  --from-literal=KEYCLOAK_DB_PASSWORD="$(gen)" \
  --from-literal=TROC_DB_PASSWORD="$(gen)" \
  --from-literal=NOTIFICATIONS_DB_PASSWORD="$(gen)" \
  --from-literal=CATALOGUE_DB_PASSWORD="$(gen)" \
  --from-literal=COMMANDES_DB_PASSWORD="$(gen)"
creer petitemaison keycloak-admin generic \
  --from-literal=utilisateur=admin \
  --from-literal=mot-de-passe="$(gen)"

echo "== Autorité de certification (mkcert)"
CAROOT=$(mkcert -CAROOT)
[[ -f "$CAROOT/rootCA.pem" && -f "$CAROOT/rootCA-key.pem" ]] \
  || { echo "Autorité mkcert absente : lancer « mkcert -install »"; exit 1; }
k get namespace cert-manager >/dev/null 2>&1 || k create namespace cert-manager >/dev/null
creer cert-manager autorite-petitemaison tls \
  --cert="$CAROOT/rootCA.pem" --key="$CAROOT/rootCA-key.pem"

echo
echo "Ensuite : kubectl apply -k k8s/   puis   ./scripts/k8s-comptes-demo.sh"
