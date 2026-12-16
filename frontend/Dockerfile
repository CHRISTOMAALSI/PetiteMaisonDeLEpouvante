# syntax=docker/dockerfile:1
# Image du front Angular de La Petite Maison de l'Épouvante.
# Images de base récupérées via mirror.gcr.io (miroir Google de Docker Hub) : Docker Hub
# limite les téléchargements anonymes, ce qui bloquait la CI.

# ---------- Étape 1 : compilation Angular ----------
FROM mirror.gcr.io/library/node:26-alpine AS build
WORKDIR /app

# Dépendances d'abord (couche réutilisée tant que package*.json ne change pas).
# npm ci : versions exactes du package-lock.json ; --ignore-scripts : aucun script
# d'installation des paquets n'est exécuté (Angular n'en a pas besoin).
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --ignore-scripts --no-audit --no-fund

# Uniquement ce qui sert à la compilation (jamais de copie complète du dossier :
# aucun risque d'embarquer un fichier local sensible)
COPY angular.json tsconfig.json tsconfig.app.json ./
COPY public public
COPY src src
RUN npm run build:prod

# ---------- Étape 2 : fichiers servis par nginx (sans Node, sans root) ----------
FROM mirror.gcr.io/nginxinc/nginx-unprivileged:1.29-alpine
LABEL org.opencontainers.image.source="https://github.com/CHRISTOMAALSI/PetiteMaisonDeLEpouvante" \
      org.opencontainers.image.description="La Petite Maison de l'Épouvante - application web Angular"

# Modèles traités au démarrage par l'image nginx : les ${VARIABLES} sont remplacées
# par les variables d'environnement (une seule image pour tous les environnements)
COPY nginx/default.conf.template nginx/config.json.template /etc/nginx/templates/
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html

# Correctifs de sécurité des paquets système, retrait du config.json de développement
# (il est généré au démarrage), puis retour à l'utilisateur non root
USER root
RUN apk upgrade --no-cache \
 && rm -f /usr/share/nginx/html/config.json
USER nginx

# Valeurs par défaut (poste local) ; surchargées par Docker Compose ou Kubernetes
ENV API_URL=http://localhost:8080/api \
    API_ORIGIN=http://localhost:8080 \
    OIDC_AUTHORITY=http://localhost:8280/realms/petitemaison \
    AUTH_ORIGIN=http://localhost:8280 \
    OIDC_CLIENT_ID=petitemaison-front

EXPOSE 8080

HEALTHCHECK --interval=10s --timeout=3s --retries=3 \
  CMD wget -qO /dev/null http://127.0.0.1:8080/ || exit 1
