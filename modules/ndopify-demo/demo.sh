#!/usr/bin/env bash
# Starts the demo: the ndopify-demo mock on 127.0.0.1:8090 and one web app against it, then prints one sign-in link
# per persona of that app:
#   demo.sh partner-central   Partner Central on http://localhost:8081
#   demo.sh esignature        the e-signature portal on http://localhost:8083
# Ctrl-C stops both. See modules/ndopify-demo/README.md.
set -euo pipefail

MOCK_PORT=8090
MOCK_URL="http://127.0.0.1:${MOCK_PORT}"

usage() {
  echo "Usage: demo.sh partner-central|esignature" >&2
  exit 2
}

[[ $# -eq 1 ]] || usage

# The app table: its label, module (and jar), port, the URL that answers once it has started, its personas, and the
# extra links to print.
case "$1" in
  partner-central)
    APP_LABEL="Partner Central"
    APP_MODULE=ndopify-partner-central
    APP_PORT=8081
    APP_READY_URL="http://localhost:8081/"
    PERSONAS=(new-agent rejected-agent busy-agent)
    LINKS=()
    ;;
  esignature)
    APP_LABEL="E-signature portal"
    APP_MODULE=ndopify-esignature
    APP_PORT=8083
    APP_READY_URL="http://localhost:8083/actuator/health"
    PERSONAS=(contract-party)
    LINKS=("Offer: http://localhost:8083/offers/00000000-0000-4000-8000-000000009002")
    ;;
  *)
    usage
    ;;
esac

cd "$(dirname "$0")/../.."

if ! command -v lsof >/dev/null 2>&1; then
  echo "lsof is required to check that ports ${MOCK_PORT} and ${APP_PORT} are free: install it, then run demo.sh again." >&2
  exit 1
fi

for port in "$MOCK_PORT" "$APP_PORT"; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "Port ${port} is in use: stop the process using it, then run demo.sh again." >&2
    exit 1
  fi
done

if ! mvn -q -Pfast -DskipTests -Dspring-boot.repackage.skip=false -pl "modules/ndopify-demo,modules/${APP_MODULE}" -am install; then
  echo "Build failed: see the Maven output above." >&2
  exit 1
fi

PIDS=()
stop() {
  for pid in "${PIDS[@]:-}"; do
    [[ -n "$pid" ]] && kill "$pid" 2>/dev/null || true
  done
  wait 2>/dev/null || true
}
trap stop EXIT INT TERM

java -jar modules/ndopify-demo/target/ndopify-demo.jar &
PIDS+=($!)

for _ in $(seq 1 60); do
  curl -sf "${MOCK_URL}/v1/tenants" >/dev/null && break
  sleep 1
done
if ! curl -sf "${MOCK_URL}/v1/tenants" >/dev/null; then
  echo "The demo backend did not start within 60 s: see its output above." >&2
  exit 1
fi

java -jar "modules/${APP_MODULE}/target/${APP_MODULE}.jar" \
  --ndopify.server.api.base-url="${MOCK_URL}" &
PIDS+=($!)

for _ in $(seq 1 90); do
  curl -s -o /dev/null "$APP_READY_URL" && break
  sleep 1
done
if ! curl -s -o /dev/null "$APP_READY_URL"; then
  echo "${APP_LABEL} did not start within 90 s: see its output above." >&2
  exit 1
fi

echo
echo "${APP_LABEL}: http://localhost:${APP_PORT}"
echo "Sign in as:"
for persona in "${PERSONAS[@]}"; do
  printf '  %-15s http://localhost:%s/demo/sign-in?persona=%s\n' "$persona" "$MOCK_PORT" "$persona"
done
for link in "${LINKS[@]:-}"; do
  if [[ -n "$link" ]]; then echo "$link"; fi
done
echo "Stop: Ctrl-C"

wait
