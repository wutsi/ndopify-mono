#!/usr/bin/env bash
# Starts the sandbox: the ndopify-sandbox mock on 127.0.0.1:8090 and the web apps of a mode against it, then prints their
# URLs and the mode's links:
#   sandbox.sh partner-central   Partner Central on http://localhost:8081, and one sign-in link per persona
#   sandbox.sh esignature        the e-signature portal on http://localhost:8083, its persona's sign-in link and the offer
#                                (both also print the command that gets a persona's access token from the command line)
#   sandbox.sh web               the public site on http://localhost:8082 and Partner Central (its public wizards), and
#                                one URL per public listing of the world, with its state; no account
#   sandbox.sh all               the three apps at once, every persona's sign-in link, the offer and the public listings:
#                                the bir presenter's set-up step (.agents/project-profile.yaml, environment.sandbox.before)
# Every mode also starts the inbox that receives every e-mail the sandbox sends (Mailpit, on http://localhost:8026).
# Ctrl-C stops them all, and deletes the inbox's e-mails. See modules/ndopify-sandbox/README.md.
set -euo pipefail

MOCK_PORT=8090
MOCK_URL="http://127.0.0.1:${MOCK_PORT}"
# Not 1025 and 8025: a developer's own Mailpit uses them
INBOX_SMTP_PORT=1026
INBOX_PORT=8026

usage() {
  echo "Usage: sandbox.sh partner-central|esignature|web|all" >&2
  exit 2
}

[[ $# -eq 1 ]] || usage

# The app table: an app's label, module (and jar), port and the URL that answers once it has started.
app() {
  case "$1" in
    partner-central)
      APP_LABEL="Partner Central"
      APP_MODULE=ndopify-partner-central
      APP_PORT=8081
      APP_READY_URL="http://localhost:8081/"
      ;;
    esignature)
      APP_LABEL="E-signature portal"
      APP_MODULE=ndopify-esignature
      APP_PORT=8083
      APP_READY_URL="http://localhost:8083/actuator/health"
      ;;
    web)
      APP_LABEL="Public site"
      APP_MODULE=ndopify-web
      APP_PORT=8082
      APP_READY_URL="http://localhost:8082/actuator/health"
      ;;
  esac
}

# The mode table: its apps (the first is the one shown first), its personas, its extra links, and whether it prints
# the public listings.
PUBLIC_LISTINGS=false
case "$1" in
  partner-central)
    APPS=(partner-central)
    PERSONAS=(new-agent rejected-agent busy-agent)
    LINKS=()
    ;;
  esignature)
    APPS=(esignature)
    PERSONAS=(contract-party)
    LINKS=("Offer: http://localhost:8083/offers/00000000-0000-4000-8000-000000009002")
    ;;
  web)
    APPS=(web partner-central)
    PERSONAS=()
    LINKS=()
    PUBLIC_LISTINGS=true
    ;;
  all)
    # The public site last: the presenter waits for its health URL, so every app is up once it answers
    APPS=(partner-central esignature web)
    PERSONAS=(new-agent rejected-agent busy-agent contract-party)
    LINKS=("Offer: http://localhost:8083/offers/00000000-0000-4000-8000-000000009002")
    PUBLIC_LISTINGS=true
    ;;
  *)
    usage
    ;;
esac

cd "$(dirname "$0")/../.."

PORTS=("$MOCK_PORT" "$INBOX_SMTP_PORT" "$INBOX_PORT")
MODULES="modules/ndopify-sandbox"
for name in "${APPS[@]}"; do
  app "$name"
  PORTS+=("$APP_PORT")
  MODULES="${MODULES},modules/${APP_MODULE}"
done

if ! command -v lsof >/dev/null 2>&1; then
  echo "lsof is required to check that ports ${PORTS[*]} are free: install it, then run sandbox.sh again." >&2
  exit 1
fi

for port in "${PORTS[@]}"; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "Port ${port} is in use: stop the process using it, then run sandbox.sh again." >&2
    exit 1
  fi
done

if ! command -v mailpit >/dev/null 2>&1; then
  echo "mailpit is required, for the sandbox's inbox: install it (brew install mailpit), then run sandbox.sh again." >&2
  exit 1
fi

if ! mvn -q -Pfast -DskipTests -Dspring-boot.repackage.skip=false -pl "$MODULES" -am install; then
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

# start <label> <ready URL> <seconds> <command...>: starts the command in the background, then waits until the URL
# answers; stops the sandbox, naming the label, if it does not within the given seconds.
start() {
  local label="$1" url="$2" seconds="$3"
  shift 3
  "$@" &
  PIDS+=($!)
  for _ in $(seq 1 "$seconds"); do
    curl -s -o /dev/null "$url" && return 0
    sleep 1
  done
  if ! curl -s -o /dev/null "$url"; then
    echo "${label} did not start within ${seconds} s: see its output above." >&2
    exit 1
  fi
}

# env -i: a developer's MP_* settings can relay the e-mails. No database file: Mailpit then deletes its e-mails when it stops.
start "The sandbox inbox" "http://127.0.0.1:${INBOX_PORT}/readyz" 15 \
  env -i PATH="$PATH" HOME="$HOME" mailpit --quiet --disable-version-check --smtp-disable-rdns \
  --smtp "127.0.0.1:${INBOX_SMTP_PORT}" --listen "127.0.0.1:${INBOX_PORT}"

start "The sandbox backend" "${MOCK_URL}/v1/tenants" 60 java -jar modules/ndopify-sandbox/target/ndopify-sandbox.jar

for name in "${APPS[@]}"; do
  app "$name"
  start "$APP_LABEL" "$APP_READY_URL" 90 \
    java -jar "modules/${APP_MODULE}/target/${APP_MODULE}.jar" --ndopify.server.api.base-url="${MOCK_URL}"
done

echo
for name in "${APPS[@]}"; do
  app "$name"
  echo "${APP_LABEL}: http://localhost:${APP_PORT}"
done
echo "Inbox (every e-mail the sandbox sends): http://localhost:${INBOX_PORT}"
if [[ ${#PERSONAS[@]} -gt 0 ]]; then
  echo "Sign in as:"
  for persona in "${PERSONAS[@]}"; do
    printf '  %-15s http://localhost:%s/sandbox/sign-in?persona=%s\n' "$persona" "$MOCK_PORT" "$persona"
  done
  # The command only: the script never calls the route, so no token reaches this terminal
  echo "Access token (command line): curl -fsS '${MOCK_URL}/sandbox/access-token?persona=<persona>'"
fi
for link in "${LINKS[@]:-}"; do
  if [[ -n "$link" ]]; then echo "$link"; fi
done
if [[ "$PUBLIC_LISTINGS" == true ]]; then
  echo "Public listings:"
  curl -sf "${MOCK_URL}/sandbox/public-listings" | while read -r state url; do
    printf '  %-12s %s\n' "$state" "$url"
  done
fi
echo "Stop: Ctrl-C"

wait
