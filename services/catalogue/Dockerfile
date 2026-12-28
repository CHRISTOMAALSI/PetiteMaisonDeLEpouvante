# syntax=docker/dockerfile:1
# Image du composant catalogue de La Petite Maison de l'Épouvante.
# Images de base récupérées via mirror.gcr.io (miroir Google de Docker Hub) : Docker Hub
# limite les téléchargements anonymes, ce qui bloquait la CI.

# ---------- Étape 1 : compilation (JDK complet + Maven Wrapper) ----------
FROM mirror.gcr.io/library/eclipse-temurin:25-jdk-alpine AS build
WORKDIR /app

COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY src src

# Cache Maven conservé entre deux constructions (dépendances non retéléchargées).
# sharing=locked : les constructions parallèles utilisent le cache chacune leur tour.
# Les tests tournent dans la CI du composant, pas pendant la construction de l'image.
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    ./mvnw -B -q package -DskipTests \
 && cp target/catalogue-*.jar /app/app.jar

# ---------- Étape 2 : exécution (JRE seul, sans outil de compilation) ----------
FROM mirror.gcr.io/library/eclipse-temurin:25-jre-alpine
# Relie l'image publiée sur ghcr.io au dépôt GitHub
LABEL org.opencontainers.image.source="https://github.com/CHRISTOMAALSI/PetiteMaisonDeLEpouvante" \
      org.opencontainers.image.description="La Petite Maison de l'Épouvante - service catalogue (produits, images et stock de la boutique)"
WORKDIR /app

# Correctifs de sécurité des paquets système (l'image de base peut avoir quelques jours
# de retard), puis utilisateur dédié : le programme ne tourne jamais en root.
RUN apk upgrade --no-cache \
 && addgroup -S petitemaison && adduser -S petitemaison -G petitemaison
USER petitemaison

COPY --from=build --chown=petitemaison:petitemaison /app/app.jar app.jar

# 8083 : API ; 8093 : port technique (santé, métriques), jamais exposé à l'extérieur
EXPOSE 8083 8093

# La JVM s'adapte à la mémoire allouée au conteneur
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"

HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=5 \
  CMD wget -qO /dev/null http://localhost:8093/actuator/health/readiness || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
