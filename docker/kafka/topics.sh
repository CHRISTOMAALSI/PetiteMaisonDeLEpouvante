#!/bin/bash
# Déclaration des topics Kafka (idempotent : ne recrée pas un topic existant).
# Utilisé comme contrôle de santé du conteneur Kafka (voir compose.yaml).
#
# Topic              Producteur  Consommateur   Contenu
# troc.annonces      troc        notifications  AnnoncePubliee (clé = id de l'annonce)
set -euo pipefail

KAFKA_TOPICS=/opt/kafka/bin/kafka-topics.sh
BOOTSTRAP=localhost:9092

creer_topic() {
  local nom=$1 partitions=$2 retention_ms=$3
  "$KAFKA_TOPICS" --bootstrap-server "$BOOTSTRAP" --create --if-not-exists \
    --topic "$nom" --partitions "$partitions" --replication-factor 1 \
    --config retention.ms="$retention_ms" >/dev/null
}

# 3 partitions : jusqu'à 3 instances de notifications peuvent consommer en parallèle.
# 7 jours de rétention : un consommateur arrêté peut rattraper son retard.
creer_topic troc.annonces 3 604800000
