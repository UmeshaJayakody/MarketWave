#!/usr/bin/env bash
# End-to-end smoke test of the identity flow through the API gateway.
# Usage: deploy/scripts/smoke-identity.sh [gateway-url]   (default http://localhost:8080)
# Needs: curl, the stack running (gateway, identity-service, Mailpit).
set -euo pipefail

GATEWAY=${1:-http://localhost:8080}
MAILPIT=${MAILPIT_URL:-http://localhost:8025}
JAR=$(mktemp)
EMAIL="smoke-$(date +%s)@example.com"
PASSWORD="Kandy-Lake-2026"
pass() { printf '  \033[32mok\033[0m  %s\n' "$1"; }
fail() { printf '  \033[31mFAIL\033[0m %s\n' "$1"; exit 1; }
field() { sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p"; }

echo "Identity smoke test against $GATEWAY"

code=$(curl -s -o /dev/null -w '%{http_code}' "$GATEWAY/.well-known/jwks.json")
[ "$code" = 200 ] && pass "JWKS published through the gateway" || fail "JWKS returned $code"

body=$(curl -s -c "$JAR" -H 'Content-Type: application/json' -X POST "$GATEWAY/api/v1/auth/register" \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\",\"firstName\":\"Smoke\",\"country\":\"LK\",\"seller\":true}")
token=$(echo "$body" | field accessToken)
[ -n "$token" ] && pass "registered $EMAIL" || fail "register: $body"
grep -q mw_refresh "$JAR" && pass "refresh cookie set" || fail "no refresh cookie"

me=$(curl -s -H "Authorization: Bearer $token" "$GATEWAY/api/v1/me")
echo "$me" | grep -q "\"email\":\"$EMAIL\"" && pass "GET /me with the access token" || fail "me: $me"

code=$(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer not.a.jwt" "$GATEWAY/api/v1/me")
[ "$code" = 401 ] && pass "forged token rejected at the edge (401)" || fail "forged token returned $code"

refreshed=$(curl -s -b "$JAR" -c "$JAR" -X POST "$GATEWAY/api/v1/auth/refresh")
echo "$refreshed" | grep -q accessToken && pass "refresh rotated the session" || fail "refresh: $refreshed"

sleep 2
if curl -s "$MAILPIT/api/v1/search?query=to:$EMAIL" | grep -q '"messages_count":[1-9]'; then
  pass "verification email delivered to Mailpit"
else
  fail "no verification email for $EMAIL in Mailpit"
fi

code=$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -X POST "$GATEWAY/api/v1/auth/logout")
[ "$code" = 204 ] && pass "logout" || fail "logout returned $code"

rm -f "$JAR"
echo "All identity checks passed."
