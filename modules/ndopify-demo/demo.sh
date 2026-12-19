#!/usr/bin/env bash
# Starts the demo: the ndopify-demo mock on 127.0.0.1:8090 and Partner Central on http://localhost:8081 against it,
# then prints one sign-in link per persona. Ctrl-C stops both. See modules/ndopify-demo/README.md.
set -euo pipefail

MOCK_PORT=8090
NPC_PORT=8081
MOCK_URL="http://127.0.0.1:${MOCK_PORT}"
PERSONAS=(new-agent rejected-agent busy-agent)

usage() {
  echo "Usage: demo.sh partner-central" >&2
  exit 2
}

[[ $# -eq 1 && "$1" == "partner-central" ]] || usage

cd "$(dirname "$0")/../.."

if ! command -v lsof >/dev/null 2>&1; then
  echo "lsof is required to check that ports ${MOCK_PORT} and ${NPC_PORT} are free: install it, then run demo.sh again." >&2
  exit 1
fi

for port in "$MOCK_PORT" "$NPC_PORT"; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "Port ${port} is in use: stop the process using it, then run demo.sh again." >&2
    exit 1
  fi
done

if ! mvn -q -Pfast -DskipTests -Dspring-boot.repackage.skip=false -pl modules/ndopify-demo,modules/ndopify-partner-central -am install; then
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

java -jar modules/ndopify-partner-central/target/ndopify-partner-central.jar \
  --ndopify.server.api.base-url="${MOCK_URL}" &
PIDS+=($!)

for _ in $(seq 1 90); do
  curl -s -o /dev/null "http://localhost:${NPC_PORT}/" && break
  sleep 1
done
if ! curl -s -o /dev/null "http://localhost:${NPC_PORT}/"; then
  echo "Partner Central did not start within 90 s: see its output above." >&2
  exit 1
fi

echo
echo "Partner Central: http://localhost:${NPC_PORT}"
echo "Sign in as:"
for persona in "${PERSONAS[@]}"; do
  printf '  %-15s http://localhost:%s/demo/sign-in?persona=%s\n' "$persona" "$MOCK_PORT" "$persona"
done
echo "Stop: Ctrl-C"

wait
