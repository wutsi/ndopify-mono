#!/usr/bin/env bash
# Waits for an app's health endpoint to answer HTTP 200 after its Heroku deploy, and fails when it does not within
# the timeout. Usage: wait-for-health.sh <url> [timeout-seconds]  (default 300)
set -euo pipefail

url="${1:?usage: wait-for-health.sh <url> [timeout-seconds]}"
timeout="${2:-300}"
deadline=$(( $(date +%s) + timeout ))
attempt=0

while true; do
    attempt=$((attempt + 1))
    status=$(curl -sS -o /dev/null -w '%{http_code}' --connect-timeout 5 --max-time 10 "$url" 2>/dev/null || true)
    if [[ "$status" == "200" ]]; then
        echo "GET $url answered HTTP 200 after $attempt attempt(s)"
        exit 0
    fi
    remaining=$(( deadline - $(date +%s) ))
    if (( remaining <= 0 )); then
        echo "::error::GET $url did not answer HTTP 200 within ${timeout}s (last status: ${status:-none})" >&2
        exit 1
    fi
    delay=$(( (1 << (attempt < 4 ? attempt - 1 : 3)) + RANDOM % 2 ))
    (( delay > remaining )) && delay=$remaining
    sleep "$delay"
done
