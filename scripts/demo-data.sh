#!/usr/bin/env bash
# Fills a fresh installation with two customers, their accounts and some history, through the public API.
# Usage: scripts/demo-data.sh [base-url]   (default http://localhost:3000, needs curl and jq)
set -euo pipefail

BASE="${1:-http://localhost:3000}/api/v1"
ADMIN_USER="${ADMIN_USERNAME:-admin}"
ADMIN_PASS="${ADMIN_PASSWORD:-admin12345}"

login() {
  curl -fsS "$BASE/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$1\",\"password\":\"$2\"}" | jq -r .accessToken
}

call() {
  local token=$1 method=$2 path=$3 body=${4:-}
  curl -fsS -X "$method" "$BASE$path" -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -H "Idempotency-Key: $(uuidgen 2>/dev/null || cat /proc/sys/kernel/random/uuid)" ${body:+-d "$body"}
}

money() {
  local token=$1 path=$2 body=$3
  call "$token" POST "$path" "$body" >/dev/null 2>&1 || echo "  rejected: $path $body"
}

ADMIN=$(login "$ADMIN_USER" "$ADMIN_PASS")

create_customer() {
  call "$ADMIN" POST /customers "$1" | jq -r .id
}

AYSE=$(create_customer '{"firstName":"Ayşe","lastName":"Yılmaz","email":"ayse@example.com","phone":"+90 532 000 00 01","username":"ayse","password":"ayse12345"}')
MEHMET=$(create_customer '{"firstName":"Mehmet","lastName":"Demir","email":"mehmet@example.com","username":"mehmet","password":"mehmet12345"}')

AYSE_TOKEN=$(login ayse ayse12345)
MEHMET_TOKEN=$(login mehmet mehmet12345)

AYSE_MAIN=$(call "$AYSE_TOKEN" POST "/customers/$AYSE/accounts" '{"currency":"TRY","name":"Vadesiz"}' | jq -r .id)
AYSE_SAVINGS=$(call "$AYSE_TOKEN" POST "/customers/$AYSE/accounts" '{"currency":"TRY","name":"Birikim"}' | jq -r .id)
AYSE_USD=$(call "$AYSE_TOKEN" POST "/customers/$AYSE/accounts" '{"currency":"USD","name":"Dolar"}' | jq -r .id)
MEHMET_MAIN_JSON=$(call "$MEHMET_TOKEN" POST "/customers/$MEHMET/accounts" '{"currency":"TRY","name":"Maaş hesabı"}')
MEHMET_MAIN=$(echo "$MEHMET_MAIN_JSON" | jq -r .id)
MEHMET_NUMBER=$(echo "$MEHMET_MAIN_JSON" | jq -r .accountNumber)
AYSE_SAVINGS_NUMBER=$(call "$AYSE_TOKEN" GET "/accounts/$AYSE_SAVINGS" | jq -r .accountNumber)

money "$AYSE_TOKEN" /transactions/deposits "{\"accountId\":$AYSE_MAIN,\"amount\":\"42500.00\",\"description\":\"Maaş\"}"
money "$AYSE_TOKEN" /transactions/deposits "{\"accountId\":$AYSE_USD,\"amount\":\"1200.00\",\"description\":\"Döviz\"}"
money "$MEHMET_TOKEN" /transactions/deposits "{\"accountId\":$MEHMET_MAIN,\"amount\":\"18750.00\",\"description\":\"Maaş\"}"
money "$AYSE_TOKEN" /transactions/transfers "{\"fromAccountId\":$AYSE_MAIN,\"toAccountNumber\":\"$MEHMET_NUMBER\",\"amount\":\"4500.00\",\"description\":\"Kira payı\"}"
money "$AYSE_TOKEN" /transactions/transfers "{\"fromAccountId\":$AYSE_MAIN,\"toAccountNumber\":\"$AYSE_SAVINGS_NUMBER\",\"amount\":\"10000.00\",\"description\":\"Birikime aktarım\"}"
money "$AYSE_TOKEN" /transactions/withdrawals "{\"accountId\":$AYSE_MAIN,\"amount\":\"2000.00\",\"description\":\"ATM\"}"
money "$MEHMET_TOKEN" /transactions/transfers "{\"fromAccountId\":$MEHMET_MAIN,\"toAccountNumber\":\"$AYSE_SAVINGS_NUMBER\",\"amount\":\"750.50\",\"description\":\"Yemek hesabı\"}"
money "$MEHMET_TOKEN" /transactions/withdrawals "{\"accountId\":$MEHMET_MAIN,\"amount\":\"50000.00\",\"description\":\"Yetersiz bakiye örneği\"}"

echo "Demo data ready. Logins: admin/$ADMIN_PASS, ayse/ayse12345, mehmet/mehmet12345"
