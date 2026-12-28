#!/bin/bash
# Exécuté automatiquement par l'image PostgreSQL au PREMIER démarrage (volume vide).
# Crée une base logique et un utilisateur dédié par composant.
# Les tables sont ensuite créées par chaque service (migrations Flyway), pas ici.
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
    CREATE USER keycloak WITH PASSWORD '${KEYCLOAK_DB_PASSWORD}';
    CREATE DATABASE keycloak OWNER keycloak;

    CREATE USER troc WITH PASSWORD '${TROC_DB_PASSWORD}';
    CREATE DATABASE troc OWNER troc;

    CREATE USER notifications WITH PASSWORD '${NOTIFICATIONS_DB_PASSWORD}';
    CREATE DATABASE notifications OWNER notifications;

    CREATE USER catalogue WITH PASSWORD '${CATALOGUE_DB_PASSWORD}';
    CREATE DATABASE catalogue OWNER catalogue;

    CREATE USER commandes WITH PASSWORD '${COMMANDES_DB_PASSWORD}';
    CREATE DATABASE commandes OWNER commandes;

    -- Moindre privilège : par défaut, PostgreSQL autorise tout utilisateur à se
    -- connecter à toute base. Chaque base n'est accessible qu'à son propriétaire.
    REVOKE CONNECT ON DATABASE keycloak      FROM PUBLIC;
    REVOKE CONNECT ON DATABASE troc          FROM PUBLIC;
    REVOKE CONNECT ON DATABASE notifications FROM PUBLIC;
    REVOKE CONNECT ON DATABASE catalogue     FROM PUBLIC;
    REVOKE CONNECT ON DATABASE commandes     FROM PUBLIC;
EOSQL
