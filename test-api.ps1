# End-to-end demo of the platform through the API Gateway. Run after .\start-all.ps1
$G = "http://localhost:8080"
$H = @{ "X-API-KEY" = "epharma-secret-key" }

function Call([string]$title, [string]$method, [string]$path, $body = $null, $headers = $H) {
    Write-Host "`n=== $title" -ForegroundColor Cyan
    Write-Host "$method $path" -ForegroundColor DarkGray
    try {
        $params = @{ Uri = "$G$path"; Method = $method; Headers = $headers; ContentType = "application/json" }
        if ($body) { $params.Body = ($body | ConvertTo-Json -Depth 5) }
        $r = Invoke-RestMethod @params
        $r | ConvertTo-Json -Depth 5
        return $r
    } catch {
        Write-Host ("HTTP " + [int]$_.Exception.Response.StatusCode) -ForegroundColor Yellow
        Write-Host $_.ErrorDetails.Message
    }
}

Call "1. No API key -> 401 from gateway" GET "/api/medicines" $null @{}
Call "2. Browse catalogue" GET "/api/medicines" | Out-Null
Call "3. Search antibiotics" GET "/api/medicines?category=ANTIBIOTIC"
Call "4. Stock of Dolo 650 (id 1)" GET "/api/inventory/medicine/1"

$order = Call "5. Place OTC order (FEFO allocation)" POST "/api/orders" @{
    customerName = "Ravi"; deliveryAddress = "MG Road, Bengaluru"
    items = @(@{ medicineId = 1; quantity = 350 }, @{ medicineId = 4; quantity = 10 })
}
Call "   Batches of Dolo 650 after order (near-expiry batch used first)" GET "/api/inventory/medicine/1/batches"

Call "6. Rx drug without prescription -> 400" POST "/api/orders" @{
    customerName = "Asha"; deliveryAddress = "Chennai"; items = @(@{ medicineId = 2; quantity = 5 })
}
Call "7. Rx drug with prescription -> 201" POST "/api/orders" @{
    customerName = "Asha"; deliveryAddress = "Chennai"; prescriptionRef = "RX-2026-0091"
    items = @(@{ medicineId = 2; quantity = 5 })
} | Out-Null
Call "8. More than available stock -> 409 (nothing reserved)" POST "/api/orders" @{
    customerName = "Ravi"; deliveryAddress = "x"; items = @(@{ medicineId = 5; quantity = 10 }, @{ medicineId = 1; quantity = 9999 })
}

$on = $order.orderNumber
Call "9. Move order to PACKED" PATCH "/api/orders/$on/status?value=PACKED" | Out-Null
Call "10. Cancel order -> stock released" POST "/api/orders/$on/cancel" | Out-Null
Call "    Dolo 650 stock back to 800" GET "/api/inventory/medicine/1"

$po = Call "11. Raise purchase order" POST "/api/purchase-orders" @{ supplierId = 1; medicineId = 4; quantity = 500; unitCost = 0.9 }
Call "12. Receive goods -> new batch in inventory" POST "/api/purchase-orders/$($po.id)/receive" @{ batchNumber = "CET-B302"; expiryDate = "2028-06-30" } | Out-Null
Call "    Cetzine stock" GET "/api/inventory/medicine/4"

Call "13. Low-stock alert" GET "/api/inventory/alerts/low-stock?threshold=100"
Call "14. Near-expiry alert (60 days)" GET "/api/inventory/alerts/near-expiry?days=60"

Write-Host "`n=== 15. Gateway routes (actuator)" -ForegroundColor Cyan
(Invoke-RestMethod "$G/actuator/gateway/routes") | ForEach-Object { "{0,-18} {1}" -f $_.route_id, $_.uri }
