# PS007 — E-Pharmaceutical Supply Chain & Order Fulfillment Platform

[![Build, Test & Publish Results](https://github.com/ChaithraGundla/soa/actions/workflows/ci.yml/badge.svg)](https://github.com/ChaithraGundla/soa/actions/workflows/ci.yml)

**Live test results:** https://chaithragundla.github.io/soa/. On every push, GitHub Actions builds all six services,
starts them, runs 24 end-to-end tests through the API gateway and publishes the results there and in the run's summary.

A microservices platform built with **Spring Boot 3.5**, **Spring Cloud 2025.0**, **Netflix Eureka** (service discovery) and
**Spring Cloud Gateway** (API gateway). The full write-up of all three phases (requirements, service identification and
discovery, gateway configuration) is in [docs/PS007_Project_Report.md](docs/PS007_Project_Report.md).

## Modules

| Module | Port | Role |
|--------|------|------|
| `discovery-server` | 8761 | Eureka service registry |
| `api-gateway` | 8080 | Single entry point: routing, API-key auth, logging, circuit breaker, retry, CORS |
| `medicine-catalog-service` | 8081 | Medicine master data (Rx/OTC, price, category) |
| `inventory-service` | 8082 | Batch + expiry stock, FEFO reservation, alerts |
| `order-service` | 8083 | Order placement and lifecycle; calls catalog + inventory |
| `supplier-service` | 8084 | Suppliers and purchase orders; goods receipt adds stock |

Each business service has its own in-memory H2 database (database-per-service) seeded with sample data.

## Requirements

* JDK 17 or newer (`java -version`)
* No Maven install needed: the Maven wrapper (`mvnw.cmd`) is included.

## Run

```powershell
.\start-all.ps1
```

This builds the project (first run only) and opens one window per service. Then open
**http://localhost:8761** and wait until all 5 services show **UP**.

Manual alternative: `.\mvnw.cmd package -DskipTests`, then `java -jar <module>\target\<module>-1.0.0.jar`
for each module, **starting `discovery-server` first**.

## Try it

```powershell
.\test-api.ps1
```

Every `/api/**` request through the gateway needs the header `X-API-KEY: epharma-secret-key`.

| Method | Gateway URL | Description |
|--------|-------------|-------------|
| GET | `/api/medicines?name=&category=` | List / search medicines |
| GET/POST/PUT/DELETE | `/api/medicines/{id}` | Catalogue CRUD |
| GET | `/api/inventory/medicine/{id}` | Available / expired quantity |
| GET | `/api/inventory/medicine/{id}/batches` | Batches with expiry |
| POST | `/api/inventory/batches` | Add a batch |
| GET | `/api/inventory/alerts/low-stock?threshold=100` | Low-stock alert |
| GET | `/api/inventory/alerts/near-expiry?days=90` | Near-expiry alert |
| POST | `/api/orders` | Place an order |
| GET | `/api/orders?status=&customer=` | List orders |
| PATCH | `/api/orders/{orderNumber}/status?value=PACKED` | Advance the order status |
| POST | `/api/orders/{orderNumber}/cancel` | Cancel and release the stock |
| GET/POST | `/api/suppliers` | Suppliers |
| POST | `/api/purchase-orders` | Raise a purchase order |
| POST | `/api/purchase-orders/{id}/receive` | Goods receipt: adds the batch to inventory |
| GET | `/actuator/gateway/routes` | Live gateway route table |

Sample order:

```json
POST http://localhost:8080/api/orders
X-API-KEY: epharma-secret-key
Content-Type: application/json

{
  "customerName": "Asha",
  "deliveryAddress": "Anna Nagar, Chennai",
  "prescriptionRef": "RX-2026-0091",
  "items": [ { "medicineId": 2, "quantity": 5 }, { "medicineId": 1, "quantity": 20 } ]
}
```

## Demonstrating discovery and load balancing

```powershell
java -jar inventory-service\target\inventory-service-1.0.0.jar --server.port=8092
```

A second `INVENTORY-SERVICE` instance appears in Eureka. Calling
`GET /api/inventory/instance` repeatedly through the gateway alternates between ports 8082 and 8092 (round-robin).
Stop both instances and the same call returns the gateway's **503 fallback** JSON instead of an error page.

## Changing the API key

Set the `GATEWAY_API_KEY` environment variable before starting the gateway.
