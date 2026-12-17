#!/usr/bin/env bash
# Daily demo dataset reset for KopiNusa (install as `0 20 * * *` UTC = 03:00 WIB)
set -euo pipefail

APP_DIR="${APP_DIR:-/home/fendi/my-apps/fnb-pos}"
ENV_FILE="${APP_DIR}/.env.prod"

if [ -f "$ENV_FILE" ]; then
  set -a
  # shellcheck disable=SC1090
  source "$ENV_FILE"
  set +a
fi

BASE_URL="http://${BIND_ADDR:-127.0.0.1}:${FRONTEND_PORT:-3030}/api/v1"
TS="$(date -u '+%Y-%m-%dT%H:%M:%SZ')"

echo "[$TS] Starting KopiNusa daily demo reset against ${BASE_URL}..."

LOGIN_JSON="$(curl -fsS -X POST "${BASE_URL}/auth/demo-login" \
  -H "Content-Type: application/json" \
  -d '{"role":"OWNER"}')"

ACCESS_TOKEN="$(printf '%s' "$LOGIN_JSON" | python3 -c "import sys,json; print(json.load(sys.stdin)['data']['accessToken'])")"

if [ -z "$ACCESS_TOKEN" ]; then
  echo "[$TS] ERROR: Failed to obtain OWNER demo access token" >&2
  exit 1
fi

RESET_JSON="$(curl -fsS -X POST "${BASE_URL}/demo/reset" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}")"

if ! printf '%s' "$RESET_JSON" | grep -q '"success":true'; then
  echo "[$TS] ERROR: Demo reset failed: $RESET_JSON" >&2
  exit 1
fi

echo "[$TS] KopiNusa demo reset completed: $RESET_JSON"
