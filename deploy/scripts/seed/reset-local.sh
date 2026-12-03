#!/usr/bin/env bash
# Wipes the local stack's data (Postgres, Kafka, Redis, object storage) and starts it again
# empty, ready for seed.mjs, with AI search on the local Ollama models. The models volume is
# never touched: it takes a long download to rebuild.
#
#   deploy/scripts/seed/reset-local.sh            # asks first
#   deploy/scripts/seed/reset-local.sh --yes
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
COMPOSE=(docker compose -f "$ROOT/deploy/compose/docker-compose.yml")
VOLUMES=(marketwave_postgres_data marketwave_kafka_data marketwave_redis_data marketwave_object_storage_data)

if [ "${1:-}" != "--yes" ]; then
  read -r -p "Delete all local MarketWave data (users, ads, stores, payments)? [y/N] " answer
  [ "$answer" = "y" ] || [ "$answer" = "Y" ] || { echo "Nothing changed."; exit 0; }
fi

echo "Stopping the services..."
"$ROOT/deploy/scripts/run-local.sh" stop
# No -v: a plain down keeps every volume, including the Ollama models.
"${COMPOSE[@]}" --profile apps --profile ai --profile observability --profile logging --profile tools down --remove-orphans

for volume in "${VOLUMES[@]}"; do
  case $volume in *ollama*) echo "Refusing to remove $volume"; exit 1 ;; esac
  if docker volume inspect "$volume" >/dev/null 2>&1; then
    docker volume rm "$volume" >/dev/null
    echo "  removed $volume"
  fi
done
rm -f "$ROOT/deploy/scripts/seed/.cache/seed-state.json"

echo "Starting the infrastructure..."
# The database init script is copied into the Postgres image: rebuild it so new service
# databases are created on the empty volume.
"${COMPOSE[@]}" build postgres
"${COMPOSE[@]}" up -d --wait
# AI search (sentence reading, semantic matches) runs on the local Ollama models, unless
# deploy/.env.ai names a hosted model (run-local.sh reads it; the vectors stay Ollama's).
"${COMPOSE[@]}" --profile ai up -d --wait ollama
echo "Starting the services..."
if [ -f "$ROOT/deploy/.env.ai" ]; then
  "$ROOT/deploy/scripts/run-local.sh" start
else
  AI_CHAT_PROVIDER="${AI_CHAT_PROVIDER:-ollama}" AI_EMBEDDING_PROVIDER="${AI_EMBEDDING_PROVIDER:-ollama}" \
    AI_TIMEOUT="${AI_TIMEOUT:-14s}" "$ROOT/deploy/scripts/run-local.sh" start
fi

echo "Waiting for the gateway..."
for _ in $(seq 1 90); do
  if curl -fs http://localhost:8080/actuator/health >/dev/null 2>&1; then
    echo "Ready. Now run: node deploy/scripts/seed/seed.mjs"
    exit 0
  fi
  sleep 2
done
echo "The gateway did not come up; see deploy/scripts/.logs/api-gateway.log"
exit 1
