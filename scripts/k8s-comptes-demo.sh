#!/bin/bash
# =============================================================================
# Crée les comptes de démonstration dans le Keycloak du cluster : lucie et victor
# (membres), moderateur (membre et modérateur), gestionnaire (membre et gestionnaire
# de la boutique). Le realm du cluster n'en contient aucun.
#
# Mots de passe : aléatoires, affichés UNE SEULE FOIS (à noter pour la démonstration),
# jamais écrits dans le dépôt. Un compte existant est conservé tel quel.
# Passe par l'API d'administration de Keycloak, jointe depuis le poste par un
# « port-forward » (la console d'administration n'est pas publiée par l'Ingress).
#
# Prérequis : kubectl, curl, jq, openssl ; Keycloak démarré. Contexte : petitemaison-k8s.
# =============================================================================
set -euo pipefail

CONTEXTE=${KUBE_CONTEXT:-petitemaison-k8s}
NS=petitemaison
PORT=${PORT_LOCAL:-18280}
k() { kubectl --context "$CONTEXTE" -n "$NS" "$@"; }
gen() { openssl rand -base64 18 | tr -dc 'A-Za-z0-9' | head -c 14; }

# kubectl directement (pas la fonction k) : $! doit être le processus kubectl lui-même
kubectl --context "$CONTEXTE" -n "$NS" port-forward svc/keycloak "$PORT:8080" >/dev/null 2>&1 &
TUNNEL=$!
trap 'kill $TUNNEL 2>/dev/null || true' EXIT
for _ in $(seq 1 20); do curl -s -o /dev/null "http://localhost:$PORT/realms/master" && break; sleep 0.5; done

KC="http://localhost:$PORT"
ADMIN=$(k get secret keycloak-admin -o jsonpath='{.data.utilisateur}' | base64 -d)
MDP_ADMIN=$(k get secret keycloak-admin -o jsonpath='{.data.mot-de-passe}' | base64 -d)
JETON=$(curl -sf -X POST "$KC/realms/master/protocol/openid-connect/token" \
  -d client_id=admin-cli -d grant_type=password -d "username=$ADMIN" --data-urlencode "password=$MDP_ADMIN" \
  | jq -r .access_token)
API="$KC/admin/realms/petitemaison"
appel() { curl -sf -H "Authorization: Bearer $JETON" -H "Content-Type: application/json" "$@"; }

creer_compte() { # pseudo prénom nom [rôle supplémentaire]
  local pseudo=$1 prenom=$2 nom=$3 role=${4:-}
  if [[ -n $(appel "$API/users?username=$pseudo&exact=true" | jq -r '.[0].id // empty') ]]; then
    echo "  = $pseudo existe déjà : conservé"
    return
  fi
  local mdp; mdp="$(gen)#Frisson"
  appel -X POST "$API/users" -d "$(jq -n --arg u "$pseudo" --arg p "$prenom" --arg n "$nom" --arg m "$mdp" \
    '{username: $u, firstName: $p, lastName: $n, email: ($u + "@petitemaison.test"), emailVerified: true,
      enabled: true, credentials: [{type: "password", value: $m, temporary: false}]}')"
  if [[ -n $role ]]; then
    local id; id=$(appel "$API/users?username=$pseudo&exact=true" | jq -r '.[0].id')
    appel -X POST "$API/users/$id/role-mappings/realm" -d "[$(appel "$API/roles/$role")]"
  fi
  printf '  + %-11s mot de passe : %s\n' "$pseudo" "$mdp"
}

echo "== Comptes de démonstration (mots de passe affichés une seule fois)"
creer_compte lucie Lucie "Membre A"
creer_compte victor Victor "Membre B"
creer_compte moderateur "Équipe" "Modération" MODERATEUR
creer_compte gestionnaire "Équipe" "Boutique" GESTIONNAIRE
