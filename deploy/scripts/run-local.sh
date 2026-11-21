#!/usr/bin/env bash
# Runs the backend from locally built jars against the compose infrastructure, which is
# faster than building service images while developing.
#
#   cd deploy/compose && docker compose up -d        # infrastructure
#   cd backend && ./mvnw install -DskipTests          # jars
#   deploy/scripts/run-local.sh start [service...]   # default: platform + all built services
#   deploy/scripts/run-local.sh stop
#   MAIL_PROVIDER=gmail deploy/scripts/run-local.sh start   # real email (see below)
#
# Logs: deploy/scripts/.logs/<service>.log
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
# Java on Windows needs D:/... rather than Git Bash's /d/...
ROOT_FOR_JAVA=$(cygpath -m "$ROOT" 2>/dev/null || echo "$ROOT")
LOGS="$ROOT/deploy/scripts/.logs"
mkdir -p "$LOGS"

# Email goes to Mailpit (http://localhost:8025) unless MAIL_PROVIDER=gmail: then to real inboxes,
# through the account in deploy/.env.mail (git-ignored). The seed and the e2e tests read their
# emails from Mailpit, so keep it for those.
if [ "${MAIL_PROVIDER:-mailpit}" = "gmail" ]; then
  [ -f "$ROOT/deploy/.env.mail" ] || { echo "MAIL_PROVIDER=gmail needs deploy/.env.mail (see README.md, 'Email')"; exit 1; }
  set -a; . "$ROOT/deploy/.env.mail"; set +a
fi

# The AI model, when deploy/.env.ai exists (git-ignored; copy deploy/.env.ai.example): a hosted
# OpenAI-compatible model such as GitHub Models, with its address, key and model names. A setting
# given on the command line wins over the file, so `AI_CHAT_PROVIDER=ollama ... start` still works.
if [ -f "$ROOT/deploy/.env.ai" ]; then
  while IFS='=' read -r key value || [ -n "$key" ]; do
    [[ "$key" =~ ^[A-Z_][A-Z0-9_]*$ ]] || continue
    [ -n "${!key+set}" ] || export "$key=${value%$'\r'}"
  done < "$ROOT/deploy/.env.ai"
fi

PLATFORM=(config-server discovery-server api-gateway)
SERVICES=(identity-service listing-service search-service site-service chat-service commerce-service notification-service
          station-service rental-service assistant-service)

jar_for() {
  local dir
  for dir in "$ROOT/backend/infra/$1" "$ROOT/backend/services/$1"; do
    if compgen -G "$dir/target/$1-*.jar" >/dev/null; then ls "$dir"/target/"$1"-*.jar | grep -v original | head -1; return; fi
  done
}

wait_healthy() {
  local name=$1 port=$2
  for _ in $(seq 1 90); do
    if curl -fs "http://localhost:$port/actuator/health" >/dev/null 2>&1; then echo "  $name is up on :$port"; return 0; fi
    sleep 2
  done
  echo "  $name did not become healthy; see $LOGS/$name.log" >&2
  return 1
}

port_of() {
  case $1 in
    config-server) echo 8888 ;; discovery-server) echo 8761 ;; api-gateway) echo 8080 ;;
    identity-service) echo 8081 ;; listing-service) echo 8082 ;; search-service) echo 8083 ;;
    site-service) echo 8084 ;; chat-service) echo 8085 ;; commerce-service) echo 8086 ;;
    notification-service) echo 8087 ;; station-service) echo 8088 ;;
    rental-service) echo 8089 ;; assistant-service) echo 8090 ;;
  esac
}

start() {
  local targets=("$@")
  if [ ${#targets[@]} -eq 0 ]; then
    targets=("${PLATFORM[@]}")
    for service in "${SERVICES[@]}"; do [ -n "$(jar_for "$service")" ] && targets+=("$service"); done
  fi
  for name in "${targets[@]}"; do
    local jar; jar=$(jar_for "$name")
    [ -z "$jar" ] && { echo "No jar for $name (build it first)"; continue; }
    echo "Starting $name"
    # Dev defaults: a bootstrap admin (doubles as moderator) for local runs.
    CONFIG_REPO_URI="file:$ROOT_FOR_JAVA/config-repo/" \
    BOOTSTRAP_ADMIN_PASSWORD="${BOOTSTRAP_ADMIN_PASSWORD:-MarketWave-2026-dev}" \
      java -XX:TieredStopAtLevel=1 -Xss512k -XX:MaxRAMPercentage=25 -jar "$jar" >"$LOGS/$name.log" 2>&1 &
    echo $! >"$LOGS/$name.pid"
    # Platform services must be up before the next one starts.
    case $name in config-server|discovery-server) wait_healthy "$name" "$(port_of "$name")" ;; esac
  done
  for name in "${targets[@]}"; do
    case $name in config-server|discovery-server) ;; *) wait_healthy "$name" "$(port_of "$name")" || true ;; esac
  done
}

stop() {
  for pidfile in "$LOGS"/*.pid; do
    [ -e "$pidfile" ] || continue
    kill "$(cat "$pidfile")" 2>/dev/null || true
    rm -f "$pidfile"
  done
  echo "Stopped."
}

case ${1:-start} in
  start) shift || true; start "$@" ;;
  stop) stop ;;
  *) echo "usage: $0 start [service...] | stop"; exit 2 ;;
esac
