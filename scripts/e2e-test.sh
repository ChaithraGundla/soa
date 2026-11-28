#!/usr/bin/env bash
# End-to-end tests through the API Gateway.
# Writes: test-results/results.md (Markdown) and test-results/index.html (web page).
# Exit code 1 if any test fails.
#   SKIP_RESILIENCE=1  -> skip load-balancing + circuit-breaker tests (they start/stop processes)
#   PID_DIR=pids       -> where the CI workflow stored service PIDs
set -u

G="${GATEWAY_URL:-http://localhost:8080}"
KEY="X-API-KEY: ${GATEWAY_API_KEY:-epharma-secret-key}"
JSON="Content-Type: application/json"
OUT=test-results
mkdir -p "$OUT"

PASS=0; FAIL=0; ROWS=()

# record <name> <expected> <actual> <detail>
record() {
  local status="PASS"
  if [[ "$3" != "$2" ]]; then status="FAIL"; FAIL=$((FAIL+1)); else PASS=$((PASS+1)); fi
  local detail="${4//|/\\|}"
  detail="${detail:0:160}"
  ROWS+=("$status|$1|$2|$3|$detail")
  printf '%-4s  %-55s expected=%-6s got=%-6s %s\n' "$status" "$1" "$2" "$3" "$detail"
}

# req <method> <path> [body]  -> sets CODE and BODY
req() {
  local args=(-s -o "$OUT/.body" -w '%{http_code}' -X "$1" -H "$KEY")
  [[ $# -ge 3 ]] && args+=(-H "$JSON" -d "$3")
  CODE=$(curl "${args[@]}" "$G$2")
  BODY=$(cat "$OUT/.body")
}

field() { grep -o "\"$1\":[^,}]*" <<<"$BODY" | head -1 | cut -d: -f2- | tr -d '"'; }

echo "== Functional tests through $G"

CODE=$(curl -s -o /dev/null -w '%{http_code}' "$G/api/medicines")
record "Request without API key is rejected" 401 "$CODE" "gateway ApiKeyAuthFilter"

CODE=$(curl -s -o /dev/null -w '%{http_code}' -H "X-API-KEY: wrong" "$G/api/medicines")
record "Request with wrong API key is rejected" 401 "$CODE" "gateway ApiKeyAuthFilter"

req GET /api/medicines
record "List medicines via gateway (catalog service)" 200 "$CODE" "$(grep -o '"id"' <<<"$BODY" | wc -l | tr -d ' ') medicines"

HDR=$(curl -s -D - -o /dev/null -H "$KEY" "$G/api/medicines/1" | tr -d '\r')
grep -qi '^x-correlation-id:' <<<"$HDR" && grep -qi '^x-gateway: epharma-gateway' <<<"$HDR" && H=yes || H=no
record "Gateway adds X-Correlation-Id and X-Gateway headers" yes "$H" ""

req GET "/api/medicines?category=ANTIBIOTIC"
record "Search medicines by category" 200 "$CODE" "$(field name)"

req GET /api/medicines/999
record "Unknown medicine returns 404" 404 "$CODE" "$(field message)"

req GET /api/inventory/medicine/1
record "Available stock excludes expired batch" 800 "$(field availableQuantity)" "expired=$(field expiredQuantity)"

req POST /api/orders '{"customerName":"Ravi","deliveryAddress":"MG Road, Bengaluru","items":[{"medicineId":1,"quantity":350},{"medicineId":4,"quantity":10}]}'
ORDER=$(field orderNumber)
record "Place OTC order (order -> catalog + inventory)" 201 "$CODE" "$ORDER status=$(field status) total=$(field totalAmount)"

req GET /api/inventory/medicine/1/batches
B002=$(grep -o '"batchNumber":"DOLO-B002","quantity":[0-9]*' <<<"$BODY" | grep -o '[0-9]*$')
B003=$(grep -o '"batchNumber":"DOLO-B003","quantity":[0-9]*' <<<"$BODY" | grep -o '[0-9]*$')
record "FEFO: earliest-expiry batch consumed first" "0/450" "$B002/$B003" "DOLO-B002/DOLO-B003 remaining"

req POST /api/orders '{"customerName":"Asha","deliveryAddress":"Chennai","items":[{"medicineId":2,"quantity":5}]}'
record "Rx medicine without prescription is rejected" 400 "$CODE" "$(field message)"

req POST /api/orders '{"customerName":"Asha","deliveryAddress":"Chennai","prescriptionRef":"RX-2026-0091","items":[{"medicineId":2,"quantity":5}]}'
record "Rx medicine with prescription is accepted" 201 "$CODE" "$(field orderNumber)"

req POST /api/orders '{"customerName":"Ravi","deliveryAddress":"x","items":[{"medicineId":5,"quantity":10},{"medicineId":1,"quantity":9999}]}'
record "Order above available stock returns 409" 409 "$CODE" "$(field message)"

req GET /api/inventory/medicine/5
record "Failed order reserved nothing (all-or-nothing)" 250 "$(field availableQuantity)" ""

req PATCH "/api/orders/$ORDER/status?value=PACKED"
record "Order status CONFIRMED -> PACKED" PACKED "$(field status)" "$ORDER"

req POST "/api/orders/$ORDER/cancel"
record "Cancel order" CANCELLED "$(field status)" "$ORDER"

req GET /api/inventory/medicine/1
record "Cancelled order released its stock" 800 "$(field availableQuantity)" ""

req PATCH "/api/orders/$ORDER/status?value=SHIPPED"
record "Invalid status transition returns 409" 409 "$CODE" "$(field message)"

req POST /api/purchase-orders '{"supplierId":1,"medicineId":4,"quantity":500,"unitCost":0.9}'
PO=$(field id)
record "Raise purchase order (supplier -> catalog)" 201 "$CODE" "$(field poNumber)"

req POST "/api/purchase-orders/$PO/receive" '{"batchNumber":"CET-B302","expiryDate":"2030-06-30"}'
record "Receive goods (supplier -> inventory)" RECEIVED "$(field status)" ""

req GET /api/inventory/medicine/4
record "Received batch added to stock" 560 "$(field availableQuantity)" "60 - 10 ordered + 10 released + 500 received"

req GET "/api/inventory/alerts/low-stock?threshold=100"
record "Low-stock alert lists Atorva 10" 6 "$(field medicineId)" ""

CODE=$(curl -s -o /dev/null -w '%{http_code}' "$G/actuator/gateway/routes")
ROUTES=$(curl -s "$G/actuator/gateway/routes" | grep -o '"route_id"' | wc -l | tr -d ' ')
record "Gateway exposes 4 routes" 4 "$ROUTES" "/actuator/gateway/routes"

if [[ "${SKIP_RESILIENCE:-0}" != "1" ]]; then
  echo "== Discovery / load-balancing / resilience tests"
  PID_DIR="${PID_DIR:-pids}"
  java -jar inventory-service/target/inventory-service-1.0.0.jar --server.port=8092 > logs/inventory-2.log 2>&1 &
  INV2=$!
  for _ in $(seq 1 60); do
    curl -s -H 'Accept: application/json' localhost:8761/eureka/apps/INVENTORY-SERVICE | grep -q ':8092' && break; sleep 2
  done
  sleep 20   # gateway registry fetch (5 s) + load-balancer cache (5 s)
  PORTS=$(for _ in 1 2 3 4 5 6; do curl -s -H "$KEY" "$G/api/inventory/instance" | grep -o '"port":"[0-9]*"' | grep -o '[0-9]*'; done | sort -u | tr '\n' ' ')
  record "Second inventory instance registers; gateway balances across both" "8082 8092 " "$PORTS" "round-robin via lb://INVENTORY-SERVICE"

  kill "$INV2" 2>/dev/null
  [[ -f "$PID_DIR/inventory-service.pid" ]] && kill "$(cat "$PID_DIR/inventory-service.pid")" 2>/dev/null
  sleep 3
  req GET /api/inventory/medicine/1
  record "Inventory down -> gateway circuit-breaker fallback" 503 "$CODE" "$(field message)"
fi

# ---------- reports ----------
TOTAL=$((PASS+FAIL))
NOW=$(date -u '+%Y-%m-%d %H:%M UTC')
SHA="${GITHUB_SHA:-local}"
RUN_URL=""
[[ -n "${GITHUB_RUN_ID:-}" ]] && RUN_URL="${GITHUB_SERVER_URL}/${GITHUB_REPOSITORY}/actions/runs/${GITHUB_RUN_ID}"

{
  echo "## PS007 E-Pharma platform: end-to-end results"
  echo
  if [[ $FAIL -eq 0 ]]; then echo "**✅ All $TOTAL tests passed**"; else echo "**❌ $FAIL of $TOTAL tests failed**"; fi
  echo
  echo "Commit \`${SHA:0:7}\` · $NOW"
  echo
  echo "| Result | Test | Expected | Actual | Detail |"
  echo "|---|---|---|---|---|"
  for r in "${ROWS[@]}"; do
    IFS='|' read -r s n e a d <<<"$r"
    [[ $s == PASS ]] && s="✅" || s="❌"
    echo "| $s | $n | \`$e\` | \`$a\` | $d |"
  done
} > "$OUT/results.md"

esc() { sed -e 's/&/\&amp;/g' -e 's/</\&lt;/g' -e 's/>/\&gt;/g' <<<"$1"; }
{
  cat <<'HTML'
<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>E-Pharma Test Results</title>
<style>
:root{--bg:#f6f8fa;--card:#fff;--fg:#1f2328;--muted:#59636e;--line:#d1d9e0;--ok:#1a7f37;--bad:#cf222e}
@media (prefers-color-scheme:dark){:root{--bg:#0d1117;--card:#161b22;--fg:#e6edf3;--muted:#9198a1;--line:#30363d;--ok:#3fb950;--bad:#f85149}}
body{margin:0;background:var(--bg);color:var(--fg);font:15px/1.5 system-ui,-apple-system,Segoe UI,sans-serif}
main{max-width:1100px;margin:0 auto;padding:32px 16px}
h1{font-size:24px;margin:0 0 4px}.muted{color:var(--muted)}
.cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px;margin:24px 0}
.card{background:var(--card);border:1px solid var(--line);border-radius:10px;padding:14px 16px}
.card b{display:block;font-size:26px}.ok{color:var(--ok)}.bad{color:var(--bad)}
.wrap{overflow-x:auto;background:var(--card);border:1px solid var(--line);border-radius:10px}
table{border-collapse:collapse;width:100%}th,td{padding:9px 12px;border-bottom:1px solid var(--line);text-align:left;vertical-align:top}
th{font-size:13px;color:var(--muted);font-weight:600}tr:last-child td{border-bottom:0}
code{font:13px ui-monospace,Consolas,monospace}td.d{color:var(--muted);font-size:13px;word-break:break-word}
.arch{display:flex;flex-wrap:wrap;gap:8px;margin:8px 0 0}.arch span{border:1px solid var(--line);border-radius:999px;padding:2px 10px;font-size:13px;background:var(--card)}
</style></head><body><main>
<h1>PS007 · E-Pharmaceutical Supply Chain &amp; Order Fulfillment Platform</h1>
HTML
  echo "<div class=\"muted\">End-to-end tests through the API Gateway · commit <code>${SHA:0:7}</code> · $NOW"
  [[ -n "$RUN_URL" ]] && echo " · <a href=\"$RUN_URL\">workflow run</a>"
  echo "</div>"
  echo '<div class="arch"><span>Eureka :8761</span><span>API Gateway :8080</span><span>Medicine Catalog :8081</span><span>Inventory :8082</span><span>Order :8083</span><span>Supplier :8084</span></div>'
  echo "<div class=\"cards\"><div class=\"card\"><span class=\"muted\">Result</span><b class=\"$([[ $FAIL -eq 0 ]] && echo ok || echo bad)\">$([[ $FAIL -eq 0 ]] && echo 'All passed' || echo 'Failures')</b></div>"
  echo "<div class=\"card\"><span class=\"muted\">Passed</span><b class=\"ok\">$PASS</b></div><div class=\"card\"><span class=\"muted\">Failed</span><b class=\"$([[ $FAIL -eq 0 ]] && echo muted || echo bad)\">$FAIL</b></div><div class=\"card\"><span class=\"muted\">Total</span><b>$TOTAL</b></div></div>"
  echo '<div class="wrap"><table><thead><tr><th></th><th>Test</th><th>Expected</th><th>Actual</th><th>Detail</th></tr></thead><tbody>'
  for r in "${ROWS[@]}"; do
    IFS='|' read -r s n e a d <<<"$r"
    if [[ $s == PASS ]]; then icon='<span class="ok">✔</span>'; else icon='<span class="bad">✘</span>'; fi
    echo "<tr><td>$icon</td><td>$(esc "$n")</td><td><code>$(esc "$e")</code></td><td><code>$(esc "$a")</code></td><td class=\"d\">$(esc "$d")</td></tr>"
  done
  echo '</tbody></table></div></main></body></html>'
} > "$OUT/index.html"

rm -f "$OUT/.body"
echo
echo "Passed: $PASS  Failed: $FAIL  Total: $TOTAL"
[[ $FAIL -eq 0 ]]
