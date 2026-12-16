#!/bin/bash
# =============================================================================
# Vérification du socle local : PostgreSQL, Keycloak, Kafka.
# À lancer depuis la racine du dépôt, une fois le socle démarré :
#
#   (cd docker && docker compose up -d)
#   ./scripts/verifier-socle.sh
#
# Prérequis : docker, curl, jq. Code de sortie 0 si tous les contrôles réussissent.
# =============================================================================
set -uo pipefail

RACINE=$(cd "$(dirname "$0")/.." && pwd)
ENV_FILE="$RACINE/docker/.env"
KEYCLOAK=http://localhost:8280
REALM_URL="$KEYCLOAK/realms/petitemaison"
TOKEN_URL="$REALM_URL/protocol/openid-connect/token"
REALM_JSON="$RACINE/keycloak/realm-petitemaison.json"

[[ -f "$ENV_FILE" ]] || { echo "docker/.env absent : copier docker/.env.example"; exit 2; }
# shellcheck disable=SC1090
set -a; source "$ENV_FILE"; set +a

ECHECS=0
ok()     { echo "  ✅ $1"; }
echec()  { echo "  ❌ $1"; ECHECS=$((ECHECS + 1)); }
verifier() { if eval "$2"; then ok "$1"; else echec "$1"; fi; }

# Contenu (payload) d'un jeton JWT, décodé
payload() {
  local p
  p=$(echo "$1" | cut -d. -f2 | tr '_-' '/+')
  while [[ $(( ${#p} % 4 )) -ne 0 ]]; do p="$p="; done
  echo "$p" | base64 -d 2>/dev/null
}

# Mot de passe d'un compte de test, lu dans le realm (aucun identifiant dans ce script)
mdp() {
  jq -r --arg u "$1" '.users[] | select(.username == $u) | .credentials[0].value' "$REALM_JSON"
}

# Jeton d'accès d'un compte de test (client réservé au développement)
jeton() {
  curl -s -X POST "$TOKEN_URL" \
    -d client_id=petitemaison-dev -d grant_type=password \
    -d username="$1" --data-urlencode password="$2" | jq -r '.access_token // empty'
}

echo "1. Conteneurs"
for c in petitemaison-postgres petitemaison-kafka petitemaison-keycloak; do
  etat=$(docker inspect -f '{{.State.Health.Status}}' "$c" 2>/dev/null || echo absent)
  verifier "$c : $etat" '[[ "$etat" = healthy ]]'
done

echo "2. PostgreSQL"
bases=$(docker exec petitemaison-postgres psql -U "$POSTGRES_USER" -At \
  -c "SELECT string_agg(datname, ' ' ORDER BY datname) FROM pg_database WHERE datname IN ('keycloak','troc','notifications')")
verifier "bases présentes : $bases" '[[ "$bases" = "keycloak notifications troc" ]]'
acces=$(docker exec -e PGPASSWORD="$TROC_DB_PASSWORD" petitemaison-postgres \
  psql -h localhost -U troc -d troc -Atc 'SELECT 1' 2>&1)
verifier "l'utilisateur troc se connecte à sa base" '[[ "$acces" = 1 ]]'
refus=$(docker exec -e PGPASSWORD="$TROC_DB_PASSWORD" petitemaison-postgres \
  psql -h localhost -U troc -d notifications -Atc 'SELECT 1' 2>&1)
verifier "l'utilisateur troc est refusé sur la base notifications" 'echo "$refus" | grep -q "permission denied"'

echo "3. Keycloak"
emetteur=$(curl -s "$REALM_URL/.well-known/openid-configuration" | jq -r .issuer)
verifier "realm petitemaison publié (émetteur $emetteur)" '[[ "$emetteur" = "$REALM_URL" ]]'

j=$(jeton lucie "$(mdp lucie)")
roles=$(payload "$j" | jq -c '.realm_access.roles // []')
verifier "lucie obtient un jeton" '[[ -n "$j" ]]'
verifier "lucie a le rôle MEMBRE" 'echo "$roles" | jq -e "index(\"MEMBRE\")" >/dev/null'
verifier "lucie n'a pas le rôle MODERATEUR" '! echo "$roles" | jq -e "index(\"MODERATEUR\")" >/dev/null'
aud=$(payload "$j" | jq -c '.aud')
verifier "le jeton est destiné à l'API (aud = $aud)" 'echo "$aud" | grep -q petitemaison-api'
duree=$(payload "$j" | jq '.exp - .iat')
verifier "durée de vie du jeton : $duree s" '[[ "$duree" = 300 ]]'

j=$(jeton moderateur "$(mdp moderateur)")
roles=$(payload "$j" | jq -c '.realm_access.roles // []')
verifier "moderateur a les rôles MEMBRE et MODERATEUR" \
  'echo "$roles" | jq -e "index(\"MEMBRE\") and index(\"MODERATEUR\")" >/dev/null'

# Mot de passe erroné, différent à chaque lancement. Compte lucie : sa connexion réussie
# juste avant remet à zéro le compteur de la protection contre la force brute
incorrect="incorrect-$RANDOM$RANDOM"
code=$(curl -s -o /dev/null -w '%{http_code}' -X POST "$TOKEN_URL" \
  -d client_id=petitemaison-dev -d grant_type=password -d username=lucie --data-urlencode password="$incorrect")
verifier "mauvais mot de passe refusé (HTTP $code)" '[[ "$code" = 401 ]]'

erreur=$(curl -s -X POST "$TOKEN_URL" -d client_id=petitemaison-front -d grant_type=password \
  -d username=victor --data-urlencode password="$(mdp victor)" | jq -r .error)
verifier "le client front refuse la connexion par mot de passe ($erreur)" '[[ "$erreur" = unauthorized_client ]]'

redirection=$(curl -s -o /dev/null -w '%{redirect_url}' \
  "$REALM_URL/protocol/openid-connect/auth?client_id=petitemaison-front&response_type=code&scope=openid&redirect_uri=http://localhost:4200/")
verifier "le client front exige PKCE (requête sans code_challenge refusée)" \
  'echo "$redirection" | grep -q "error=invalid_request"'

echo "4. Kafka"
desc=$(docker exec petitemaison-kafka /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:9092 --describe --topic troc.annonces 2>/dev/null | head -1)
partitions=$(echo "$desc" | grep -o 'PartitionCount: [0-9]*' | grep -o '[0-9]*$')
verifier "topic troc.annonces présent avec ${partitions:-0} partitions" '[[ "$partitions" = 3 ]]'
auto=$(docker exec petitemaison-kafka /opt/kafka/bin/kafka-configs.sh --bootstrap-server localhost:9092 \
  --entity-type brokers --entity-name 1 --describe --all 2>/dev/null | grep -o 'auto.create.topics.enable=[a-z]*' | head -1)
verifier "création automatique des topics désactivée ($auto)" '[[ "$auto" = auto.create.topics.enable=false ]]'

echo
if [[ "$ECHECS" -eq 0 ]]; then echo "Socle opérationnel : tous les contrôles ont réussi."; else echo "$ECHECS contrôle(s) en échec."; fi
exit "$ECHECS"
