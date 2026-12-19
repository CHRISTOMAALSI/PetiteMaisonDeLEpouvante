#!/bin/bash
# =============================================================================
# Comptes du test de charge : charge-001 à charge-200, membres du realm petitemaison.
#
#   ./scripts/k8s-comptes-charge.sh              crée les comptes (relançable)
#   ./scripts/k8s-comptes-charge.sh --supprimer  supprime les comptes et tout ce que
#                                                le test a créé (annonces, notifications)
#
# Chaque utilisateur virtuel de k6 a son propre compte : la limitation de débit de la
# gateway s'applique par utilisateur connecté, comme pour de vrais membres. 200 comptes
# permettent au profil « rupture » de pousser le système sans buter sur cette limitation.
# Mot de passe : aléatoire, commun aux comptes de test, rangé dans le secret
# « comptes-charge » du cluster (lu par scripts/test-charge.sh), jamais affiché.
#
# Prérequis : kubectl, curl, jq, openssl ; application démarrée. Contexte : petitemaison-k8s.
# =============================================================================
set -euo pipefail

CONTEXTE=${KUBE_CONTEXT:-petitemaison-k8s}
NS=petitemaison
NOMBRE=200
PORT=${PORT_LOCAL:-18281}
k() { kubectl --context "$CONTEXTE" -n "$NS" "$@"; }
pseudos() { for i in $(seq 1 "$NOMBRE"); do printf 'charge-%03d\n' "$i"; done; }

# API d'administration de Keycloak, jointe par un port-forward (non publiée par l'Ingress)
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
identifiant() { appel "$API/users?username=$1&exact=true" | jq -r '.[0].id // empty'; }

# Requête SQL dans une base, avec le compte administrateur de PostgreSQL
sql() { # base requête
  k exec postgres-0 -- sh -c 'psql -q -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$0" -c "$1"' "$1" "$2"
}

if [[ ${1:-} == "--supprimer" ]]; then
  echo "== Suppression des comptes de test et de leurs données"
  ids=()
  for pseudo in $(pseudos); do
    id=$(identifiant "$pseudo")
    [[ -n $id ]] || continue
    ids+=("'$id'")
    appel -X DELETE "$API/users/$id"
  done
  echo "  comptes supprimés : ${#ids[@]}"
  # Annonces publiées par les comptes de test, leurs événements, et les notifications
  # qu'elles ont produites (y compris chez des membres abonnés à la même catégorie)
  sql troc "DELETE FROM annonce WHERE auteur_pseudo LIKE 'charge-%';
            DELETE FROM evenement_sortant WHERE contenu LIKE '%Test de charge%';"
  sql notifications "DELETE FROM notification WHERE titre LIKE 'Test de charge%';"
  if (( ${#ids[@]} > 0 )); then
    sql notifications "DELETE FROM centre_interet WHERE membre_id IN ($(IFS=,; echo "${ids[*]}"));"
  fi
  k delete secret comptes-charge --ignore-not-found >/dev/null
  echo "  annonces, notifications et secret comptes-charge supprimés"
  exit 0
fi

echo "== Comptes de test (charge-001 à charge-$NOMBRE)"
if ! k get secret comptes-charge >/dev/null 2>&1; then
  k create secret generic comptes-charge \
    --from-literal=mot-de-passe="$(openssl rand -base64 24 | tr -dc 'A-Za-z0-9' | head -c 20)#Charge" >/dev/null
fi
MDP=$(k get secret comptes-charge -o jsonpath='{.data.mot-de-passe}' | base64 -d)

crees=0
for pseudo in $(pseudos); do
  [[ -z $(identifiant "$pseudo") ]] || continue
  appel -X POST "$API/users" -d "$(jq -n --arg u "$pseudo" --arg m "$MDP" \
    '{username: $u, firstName: "Test", lastName: "Charge", email: ($u + "@petitemaison.test"),
      emailVerified: true, enabled: true, credentials: [{type: "password", value: $m, temporary: false}]}')"
  crees=$((crees + 1))
done
echo "  comptes créés : $crees (les comptes existants sont conservés)"
echo "  mot de passe : secret petitemaison/comptes-charge"
