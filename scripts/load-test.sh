#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────
# PayFlow Load Test — generates realistic transaction traffic
# Usage:  ./scripts/load-test.sh [total_transactions] [delay_ms]
# Example: ./scripts/load-test.sh 200 50
# ─────────────────────────────────────────────────────────────

set -euo pipefail

API_URL="${API_URL:-http://localhost:8080/api/transactions}"
TOTAL="${1:-100}"
DELAY_MS="${2:-100}"

USERS=("user-001" "user-002" "user-003" "user-004" "user-005"
       "user-006" "user-007" "user-008" "user-009" "user-010")

MERCHANTS=("Amazon" "Walmart" "Netflix" "Steam" "Uber"
           "Starbucks" "Apple Store" "Binance" "BetOnline" "PayPal Transfer")

CATEGORIES=("retail" "retail" "entertainment" "entertainment" "transport"
            "food" "electronics" "crypto" "gambling" "money_transfer")

COUNTRIES=("US" "US" "US" "UK" "DE" "JP" "BR" "RU" "NG" "CN")

CARDS=("4532" "8901" "1234" "5678" "9012")

echo "🚀 PayFlow Load Test"
echo "   Target:  $API_URL"
echo "   Total:   $TOTAL transactions"
echo "   Delay:   ${DELAY_MS}ms between requests"
echo "──────────────────────────────────────"

success=0
failed=0

for i in $(seq 1 "$TOTAL"); do
  # Pick random data
  user="${USERS[$((RANDOM % ${#USERS[@]}))]}"
  idx=$((RANDOM % ${#MERCHANTS[@]}))
  merchant="${MERCHANTS[$idx]}"
  category="${CATEGORIES[$idx]}"
  country="${COUNTRIES[$((RANDOM % ${#COUNTRIES[@]}))]}"
  card="${CARDS[$((RANDOM % ${#CARDS[@]}))]}"

  # Amount: 80% normal ($5-$500), 15% high ($1000-$5000), 5% suspicious ($5000-$20000)
  roll=$((RANDOM % 100))
  if [ $roll -lt 80 ]; then
    amount=$(python3 -c "import random; print(f'{random.uniform(5, 500):.2f}')")
  elif [ $roll -lt 95 ]; then
    amount=$(python3 -c "import random; print(f'{random.uniform(1000, 5000):.2f}')")
  else
    amount=$(python3 -c "import random; print(f'{random.uniform(5000, 20000):.2f}')")
  fi

  # Latitude/Longitude based on country
  case $country in
    US) lat="40.7128"; lon="-74.0060";;
    UK) lat="51.5074"; lon="-0.1278";;
    DE) lat="52.5200"; lon="13.4050";;
    JP) lat="35.6762"; lon="139.6503";;
    BR) lat="-23.5505"; lon="-46.6333";;
    *)  lat="39.9042"; lon="116.4074";;
  esac

  payload="{\"userId\":\"$user\",\"amount\":$amount,\"currency\":\"USD\",\"merchantName\":\"$merchant\",\"merchantCategory\":\"$category\",\"country\":\"$country\",\"latitude\":$lat,\"longitude\":$lon,\"cardLast4\":\"$card\"}"

  status=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$API_URL" \
    -H "Content-Type: application/json" \
    -d "$payload" 2>/dev/null || echo "000")

  if [ "$status" = "202" ]; then
    success=$((success + 1))
    printf "\r  [%d/%d] ✅ user=%s amount=\$%s country=%s category=%s     " \
           "$i" "$TOTAL" "$user" "$amount" "$country" "$category"
  else
    failed=$((failed + 1))
    printf "\r  [%d/%d] ❌ HTTP %s — user=%s     " "$i" "$TOTAL" "$status" "$user"
  fi

  # Delay between requests
  if [ "$DELAY_MS" -gt 0 ]; then
    sleep "$(python3 -c "print($DELAY_MS/1000)")"
  fi
done

echo ""
echo "──────────────────────────────────────"
echo "✅ Success: $success"
echo "❌ Failed:  $failed"
echo "📊 Total:   $TOTAL"

