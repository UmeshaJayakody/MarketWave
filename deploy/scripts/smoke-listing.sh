#!/usr/bin/env bash
# End-to-end smoke test of the ad flow through the API gateway, with real object storage:
# register a seller, confirm the email (via Mailpit), create an ad, upload a photo straight
# to storage with a presigned URL, wait for thumbnails, submit, approve as the bootstrap
# admin, then load the public page and the public image, and find it through search-service.
#
# Usage: deploy/scripts/smoke-listing.sh [gateway-url]
# Env:   ADMIN_EMAIL / ADMIN_PASSWORD (default: the dev bootstrap admin), MAILPIT_URL
set -euo pipefail

GATEWAY=${1:-http://localhost:8080}
MAILPIT=${MAILPIT_URL:-http://localhost:8025}
ADMIN_EMAIL=${ADMIN_EMAIL:-admin@marketwave.local}
ADMIN_PASSWORD=${ADMIN_PASSWORD:-MarketWave-2026-dev}
PHOTO="$(dirname "$0")/fixtures/sample-car.jpg"
JAR=$(mktemp)
EMAIL="seller-$(date +%s)@example.com"
pass() { printf '  \033[32mok\033[0m  %s\n' "$1"; }
fail() { printf '  \033[31mFAIL\033[0m %s\n' "$1"; exit 1; }
field() { sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p" | head -1; }
api() { curl -s -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' "$@"; }

echo "Listing smoke test against $GATEWAY"

# Seller account with a confirmed email (submitting ads requires it).
curl -s -c "$JAR" -H 'Content-Type: application/json' -X POST "$GATEWAY/api/v1/auth/register" \
  -d "{\"email\":\"$EMAIL\",\"password\":\"Kandy-Lake-2026\",\"firstName\":\"Nimal\",\"country\":\"LK\",\"seller\":true}" >/dev/null
sleep 2
MESSAGE_ID=$(curl -s "$MAILPIT/api/v1/search?query=to:$EMAIL" | sed -n 's/.*"ID":"\([^"]*\)".*/\1/p' | head -1)
[ -n "$MESSAGE_ID" ] || fail "no verification email for $EMAIL"
VERIFY_TOKEN=$(curl -s "$MAILPIT/api/v1/message/$MESSAGE_ID" | grep -o 'verify-email?token=[A-Za-z0-9_-]*' | head -1 | cut -d= -f2)
curl -s -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' -X POST "$GATEWAY/api/v1/auth/verify-email" \
  -d "{\"token\":\"$VERIFY_TOKEN\"}" | grep -q 204 && pass "seller registered and email confirmed" || fail "email verification"
TOKEN=$(curl -s -b "$JAR" -c "$JAR" -X POST "$GATEWAY/api/v1/auth/refresh" | field accessToken)

# Draft ad.
AD=$(api -X POST "$GATEWAY/api/v1/ads" -d '{"title":"Toyota Aqua 2017 G grade","description":"Single owner, full service history.",
  "categoryId":1,"brandId":1,"modelId":1,"bodyTypeId":2,"manufactureYear":2017,"registrationYear":2018,"mileageKm":58000,
  "fuelType":"HYBRID","transmission":"AUTOMATIC","condition":"USED","features":["AIR_CONDITIONING","ONE_OWNER"],
  "price":6950000,"currency":"LKR","negotiable":true,"country":"LK","city":"Kandy","showPhone":false}')
AD_ID=$(echo "$AD" | field id)
[ -n "$AD_ID" ] && pass "draft ad created" || fail "create ad: $AD"

# Presigned upload straight to object storage.
TICKET=$(api -X POST "$GATEWAY/api/v1/ads/$AD_ID/photos" \
  -d "{\"view\":\"FRONT\",\"contentType\":\"image/jpeg\",\"sizeBytes\":$(wc -c <"$PHOTO" | tr -d ' ')}")
PHOTO_ID=$(echo "$TICKET" | sed -n 's/.*"photo":{"id":"\([^"]*\)".*/\1/p')
UPLOAD_URL=$(echo "$TICKET" | field uploadUrl | sed 's/\\u0026/\&/g')
[ -n "$UPLOAD_URL" ] || fail "upload ticket: $TICKET"
PREFLIGHT=$(curl -s -o /dev/null -D - -X OPTIONS "$UPLOAD_URL" -H 'Origin: http://localhost:3000' \
  -H 'Access-Control-Request-Method: PUT' -H 'Access-Control-Request-Headers: content-type' | tr -d '\r')
echo "$PREFLIGHT" | grep -qi '^access-control-allow-origin' && pass "storage allows browser uploads (CORS)" || fail "CORS preflight: $PREFLIGHT"
code=$(curl -s -o /dev/null -w '%{http_code}' -X PUT -H 'Content-Type: image/jpeg' --data-binary @"$PHOTO" "$UPLOAD_URL")
[ "$code" = 200 ] && pass "photo uploaded directly to storage" || fail "presigned PUT returned $code"
api -X POST "$GATEWAY/api/v1/ads/$AD_ID/photos/$PHOTO_ID/complete" | grep -q PROCESSING && pass "upload confirmed" || fail "complete upload"
for _ in $(seq 1 30); do
  STATE=$(api "$GATEWAY/api/v1/ads/$AD_ID/manage")
  echo "$STATE" | grep -q '"status":"READY"' && break
  sleep 1
done
echo "$STATE" | grep -q '"status":"READY"' && pass "thumbnails generated" || fail "photo never became READY"

# Submit (first ad of a new seller goes to review) and approve as the admin.
api -X POST "$GATEWAY/api/v1/ads/$AD_ID/submit" | grep -q PENDING_REVIEW && pass "submitted, waiting for review" || fail "submit"
ADMIN_TOKEN=$(curl -s -H 'Content-Type: application/json' -X POST "$GATEWAY/api/v1/auth/login" \
  -d "{\"email\":\"$ADMIN_EMAIL\",\"password\":\"$ADMIN_PASSWORD\"}" | field accessToken)
[ -n "$ADMIN_TOKEN" ] || fail "admin login"
curl -s -H "Authorization: Bearer $ADMIN_TOKEN" -X POST "$GATEWAY/api/v1/moderation/ads/$AD_ID/approve" | grep -q '"status":"ACTIVE"' \
  && pass "approved by moderator" || fail "approve"

# Public page and image.
DETAIL=$(curl -s "$GATEWAY/api/v1/ads/$AD_ID")
SLUG=$(echo "$DETAIL" | field slug)
curl -s "$GATEWAY/api/v1/ads/$SLUG" | grep -q '"brand":"Toyota"' && pass "public page by slug: $SLUG" || fail "public page"
echo "$DETAIL" | grep -q '"displayName":"Nimal"' && pass "seller card from identity-service (load-balanced call)" || fail "seller card missing"
IMAGE=$(echo "$DETAIL" | field mediumUrl)
code=$(curl -s -o /dev/null -w '%{http_code}' "$IMAGE")
[ "$code" = 200 ] && pass "photo served publicly: $IMAGE" || fail "image returned $code"
curl -s "$GATEWAY/api/v1/ads?brandId=1&city=Kandy" | grep -q "$AD_ID" && pass "found in the feed" || fail "not in feed"

# search-service indexes it from the ListingPublished event (eventually consistent).
for _ in $(seq 1 30); do
  curl -s "$GATEWAY/api/v1/search/ads?brand=toyota&model=aqua&near=kandy&radiusKm=10&limit=60" | grep -q "$AD_ID" && break
  sleep 1
done
curl -s "$GATEWAY/api/v1/search/ads?brand=toyota&model=aqua&near=kandy&radiusKm=10&limit=60" | grep -q "$AD_ID"   && pass "indexed by search-service: found within 10 km of Kandy" || fail "not indexed by search-service"

rm -f "$JAR"
echo "All listing checks passed."
