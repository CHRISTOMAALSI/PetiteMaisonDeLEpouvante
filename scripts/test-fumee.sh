#!/bin/bash
# =============================================================================
# Test de fumée de l'application complète, lancée en conteneurs :
# vérifie que front, gateway, services, base, Kafka et Keycloak fonctionnent ENSEMBLE.
#
#   (cd docker && docker compose --profile application up -d --build --wait)
#   ./scripts/test-fumee.sh
#
# Prérequis : bash, curl, jq. Code de sortie 0 si tous les contrôles réussissent.
# Utilisé tel quel par la CI (workflow « Images »). Comptes : ceux du realm de démonstration.
# =============================================================================
set -uo pipefail

FRONT=${FRONT:-http://localhost:4200}
API=${API:-http://localhost:8080/api}
TOKEN_URL=${TOKEN_URL:-http://localhost:8280/realms/petitemaison/protocol/openid-connect/token}
# Temps laissé à un événement pour traverser Kafka (troc vers notifications ; saga des commandes)
ATTENTE_KAFKA=${ATTENTE_KAFKA:-30}

TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT

ECHECS=0
ok()    { echo "  ✅ $1"; }
echec() { echo "  ❌ $1"; ECHECS=$((ECHECS + 1)); }
verifier() { if eval "$2"; then ok "$1"; else echec "$1"; fi; }

# Code HTTP d'une requête (les autres arguments sont passés à curl)
code() { curl -s -o /dev/null -w '%{http_code}' --max-time 30 "$@"; }

# Jeton d'accès d'un compte de démonstration (client de développement, flux « password »)
jeton() {
  curl -s --max-time 30 -X POST "$TOKEN_URL" -d client_id=petitemaison-dev -d grant_type=password \
    -d "username=$1" --data-urlencode "password=$2" | jq -r '.access_token // empty'
}

echo "Front"
ENTETES=$(curl -s -D - -o /dev/null --max-time 30 "$FRONT/")
verifier "page d'accueil servie (200)" '[[ $ENTETES == *" 200"* ]]'
verifier "CSP présente, page non intégrable ailleurs" 'grep -qi "content-security-policy:.*frame-ancestors .none." <<< "$ENTETES"'
verifier "version de nginx masquée" '! grep -qi "^server: nginx/" <<< "$ENTETES"'
verifier "config.json généré au démarrage (adresse de l'API)" \
  '[[ $(curl -s --max-time 30 "$FRONT/config.json" | jq -r .apiUrl) == "$API" ]]'

echo "Gateway et accès public"
verifier "catégories publiques (200)" '[[ $(code "$API/troc/categories") == 200 ]]'
verifier "annonces publiques (200)" '[[ $(code "$API/troc/annonces") == 200 ]]'
verifier "publication refusée sans jeton (401)" \
  '[[ $(code -X POST "$API/troc/annonces" -H "Content-Type: application/json" -d "{}") == 401 ]]'

echo "Isolement des services"
verifier "troc non joignable directement (seulement via la gateway)" '[[ $(code http://localhost:8081/troc/annonces) == 000 ]]'
verifier "notifications non joignable directement" '[[ $(code http://localhost:8082/notifications/mes-notifications) == 000 ]]'
verifier "catalogue non joignable directement" '[[ $(code http://localhost:8083/catalogue/produits) == 000 ]]'
verifier "commandes non joignable directement" '[[ $(code http://localhost:8084/commandes/mes-commandes) == 000 ]]'
verifier "port technique de la gateway non publié" '[[ $(code http://localhost:8090/actuator/health) == 000 ]]'

echo "Parcours membre : centres d'intérêt, publication, notification"
LUCIE=$(jeton lucie 'Lucie#Frisson2026')
VICTOR=$(jeton victor 'Victor#Frisson2026')
MODERATEUR=$(jeton moderateur 'Moderateur#Frisson2026')
GESTIONNAIRE=$(jeton gestionnaire 'Gestionnaire#Frisson2026')
verifier "jetons obtenus auprès de Keycloak" '[[ -n $LUCIE && -n $VICTOR && -n $MODERATEUR && -n $GESTIONNAIRE ]]'

# victor ajoute GOODIES à ses centres d'intérêt (en gardant les autres)
CENTRES=$(curl -s --max-time 30 "$API/notifications/centres-interet" -H "Authorization: Bearer $VICTOR" \
  | jq -c '{categories: ((.categories // []) + ["GOODIES"] | unique)}')
verifier "victor s'abonne aux Goodies" '[[ $(code -X PUT "$API/notifications/centres-interet" \
  -H "Authorization: Bearer $VICTOR" -H "Content-Type: application/json" -d "$CENTRES") == 200 ]]'

STATUT=$(curl -s --max-time 30 -D "$TEMP/entetes" -o "$TEMP/annonce.json" -w '%{http_code}' \
  -X POST "$API/troc/annonces" -H "Authorization: Bearer $LUCIE" -H "Content-Type: application/json" \
  -d "{\"titre\":\"Annonce du test de fumée\",\"description\":\"Annonce créée par le test de fumée\",\"categorie\":\"GOODIES\",\"type\":\"DON\"}")
ANNONCE=$(jq -r '.id // empty' "$TEMP/annonce.json" 2>/dev/null)
verifier "lucie publie une annonce (201)" '[[ $STATUT == 201 && -n $ANNONCE ]]'
verifier "adresse de l'annonce créée = adresse publique de la gateway" \
  'grep -qi "^location: $API/troc/annonces/$ANNONCE" "$TEMP/entetes"'

NOTIFIE=false
for _ in $(seq 1 "$ATTENTE_KAFKA"); do
  if curl -s --max-time 30 "$API/notifications/mes-notifications?taille=50" -H "Authorization: Bearer $VICTOR" \
      | jq -e --arg id "$ANNONCE" '.contenu[] | select(.annonceId == $id)' > /dev/null 2>&1; then
    NOTIFIE=true; break
  fi
  sleep 1
done
verifier "victor est notifié (événement transmis par Kafka)" '$NOTIFIE'

# US13 : photo de l'annonce (image de test du service troc), réservée à son auteur
PHOTO="$(dirname "$0")/../services/troc/src/test/resources/images/annonce.webp"
verifier "un autre membre ne peut pas ajouter la photo (403)" '[[ $(code -X PUT "$API/troc/annonces/$ANNONCE/photo" \
  -H "Authorization: Bearer $VICTOR" -F "photo=@$PHOTO") == 403 ]]'
IMAGE=$(curl -s --max-time 30 -X PUT "$API/troc/annonces/$ANNONCE/photo" -H "Authorization: Bearer $LUCIE" \
  -F "photo=@$PHOTO" | jq -r '.imageId // empty')
verifier "lucie ajoute une photo à son annonce" '[[ -n $IMAGE ]]'
verifier "photo publique, réencodée en JPEG" \
  '[[ $(curl -s -o /dev/null -w "%{http_code} %{content_type}" --max-time 30 "$API/troc/images/$IMAGE") == "200 image/jpeg" ]]'

echo "Modération"
RETRAIT='{"motif":"Retrait par le test de fumée"}'
verifier "un membre ne peut pas retirer une annonce (403)" '[[ $(code -X POST "$API/troc/annonces/$ANNONCE/retrait" \
  -H "Authorization: Bearer $LUCIE" -H "Content-Type: application/json" -d "$RETRAIT") == 403 ]]'
verifier "le modérateur retire l'annonce (204)" '[[ $(code -X POST "$API/troc/annonces/$ANNONCE/retrait" \
  -H "Authorization: Bearer $MODERATEUR" -H "Content-Type: application/json" -d "$RETRAIT") == 204 ]]'
verifier "l'annonce retirée n'est plus visible (404)" '[[ -n $ANNONCE && $(code "$API/troc/annonces/$ANNONCE") == 404 ]]'
verifier "sa photo n'est plus servie (404)" '[[ -n $IMAGE && $(code "$API/troc/images/$IMAGE") == 404 ]]'

echo "Boutique : produit, commandes et saga (catalogue <-> commandes via Kafka)"
verifier "produits publics (200)" '[[ $(code "$API/catalogue/produits") == 200 ]]'
PRODUIT_JSON='{"nom":"Produit du test de fumée","description":"Produit créé par le test de fumée","categorie":"GOODIES","prixCentimes":1990,"stock":1,"exclusif":true,"limiteParClient":1}'
verifier "un membre ne peut pas créer de produit (403)" '[[ $(code -X POST "$API/catalogue/produits" \
  -H "Authorization: Bearer $LUCIE" -H "Content-Type: application/json" -d "$PRODUIT_JSON") == 403 ]]'
STATUT=$(curl -s --max-time 30 -o "$TEMP/produit.json" -w '%{http_code}' -X POST "$API/catalogue/produits" \
  -H "Authorization: Bearer $GESTIONNAIRE" -H "Content-Type: application/json" -d "$PRODUIT_JSON")
PRODUIT=$(jq -r '.id // empty' "$TEMP/produit.json" 2>/dev/null)
verifier "le gestionnaire crée un produit en 1 exemplaire (201)" '[[ $STATUT == 201 && -n $PRODUIT ]]'

# Commande acceptée tout de suite (202, en attente), puis confirmée ou refusée par la saga
commander() { # jeton -> identifiant de la commande
  curl -s --max-time 30 -X POST "$API/commandes" -H "Authorization: Bearer $1" -H "Content-Type: application/json" \
    -d "{\"produitId\":\"$PRODUIT\",\"quantite\":1}" | jq -r '.id // empty'
}
statut_final() { # jeton commande -> statut une fois la saga terminée (ou EN_ATTENTE après le délai)
  local statut=""
  for _ in $(seq 1 "$ATTENTE_KAFKA"); do
    statut=$(curl -s --max-time 30 "$API/commandes/$2" -H "Authorization: Bearer $1" | jq -r '"\(.statut) \(.motifRefus) \(.montantCentimes)"')
    [[ $statut != EN_ATTENTE* ]] && break
    sleep 1
  done
  echo "$statut"
}
COMMANDE_LUCIE=$(commander "$LUCIE")
verifier "lucie commande (202)" '[[ -n $COMMANDE_LUCIE ]]'
verifier "sa commande est confirmée au prix du catalogue (saga via Kafka)" \
  '[[ $(statut_final "$LUCIE" "$COMMANDE_LUCIE") == "CONFIRMEE null 1990" ]]'
COMMANDE_VICTOR=$(commander "$VICTOR")
verifier "victor commande le même produit, épuisé : refus pour rupture" \
  '[[ -n $COMMANDE_VICTOR && $(statut_final "$VICTOR" "$COMMANDE_VICTOR") == "REFUSEE RUPTURE null" ]]'
verifier "stock du produit à 0, jamais négatif" \
  '[[ $(curl -s --max-time 30 "$API/catalogue/produits/$PRODUIT" | jq -r .stock) == 0 ]]'
verifier "victor ne voit pas la commande de lucie (404)" \
  '[[ $(code "$API/commandes/$COMMANDE_LUCIE" -H "Authorization: Bearer $VICTOR") == 404 ]]'

echo
if (( ECHECS == 0 )); then echo "Test de fumée réussi"; else echo "$ECHECS contrôle(s) en échec"; fi
exit $(( ECHECS > 0 ))
