# PS007 — E-Pharmaceutical Supply Chain & Order Fulfillment Platform

**Architecture:** Microservices · Spring Boot 3.5 · Spring Cloud 2025.0 (Eureka + Spring Cloud Gateway) · H2 / Spring Data JPA

---

## Phase 1 — Problem Analysis and Requirement Specification

### 1.1 Problem Statement

Pharmaceutical distribution involves manufacturers/suppliers, central warehouses, pharmacies and end
customers. In many small and mid-sized distributors this chain is run on spreadsheets and phone calls, which causes:

| # | Problem | Impact |
|---|---------|--------|
| P1 | No single, trusted medicine catalogue (names, strengths, Rx/OTC status) | Wrong items ordered, compliance risk |
| P2 | Stock is not tracked per **batch** and **expiry date** | Expired medicines dispatched, wastage |
| P3 | Orders are accepted without checking live stock | Over-selling, cancelled orders, unhappy customers |
| P4 | Prescription-only (Rx) drugs are sold without a prescription reference | Legal / regulatory violation |
| P5 | Re-ordering from suppliers is manual and late | Stock-outs of critical drugs |
| P6 | One monolithic system — a fault in billing stops ordering | Poor availability and scalability |

### 1.2 Objective

Build a cloud-native platform, split into independently deployable microservices, that manages the
medicine catalogue, batch-wise inventory, customer order fulfilment and supplier procurement, exposed to
clients through a single, secured API Gateway with dynamic service discovery.

### 1.3 Stakeholders / Actors

| Actor | Description |
|-------|-------------|
| Customer / Pharmacy | Browses medicines, places and tracks orders |
| Pharmacist (Admin) | Maintains catalogue, verifies prescriptions |
| Warehouse Manager | Manages stock, batches, expiry, low-stock alerts |
| Procurement Officer | Manages suppliers and purchase orders |
| System (services) | Services talk to each other through discovery + load balancing |

### 1.4 Functional Requirements

| ID | Requirement | Service |
|----|-------------|---------|
| FR1 | Add / update / delete / list medicines (name, generic name, manufacturer, category, dosage form, strength, price, Rx flag) | Medicine Catalog |
| FR2 | Search medicines by name and filter by category | Medicine Catalog |
| FR3 | Record stock per medicine **per batch** with expiry date and warehouse location | Inventory |
| FR4 | Report available (non-expired) quantity per medicine | Inventory |
| FR5 | Reserve stock for an order using **FEFO** (First-Expiry-First-Out) | Inventory |
| FR6 | List low-stock and near-expiry batches | Inventory |
| FR7 | Place an order with multiple line items; validate medicine exists, price it, check Rx | Order |
| FR8 | Reject Rx-medicine orders without a prescription reference | Order |
| FR9 | Order lifecycle: `PLACED → CONFIRMED → PACKED → SHIPPED → DELIVERED`, or `CANCELLED` | Order |
| FR10 | Release reserved stock when an order is cancelled | Order + Inventory |
| FR11 | Register suppliers (name, licence no., contact, rating) | Supplier |
| FR12 | Raise purchase orders to suppliers; on **receive**, auto-add a new batch to inventory | Supplier + Inventory |
| FR13 | Single entry point for all client requests | API Gateway |
| FR14 | Services register themselves and discover each other by name | Discovery Server |

### 1.5 Non-Functional Requirements

| ID | Category | Requirement |
|----|----------|-------------|
| NFR1 | Scalability | Each service scales horizontally; gateway load-balances across instances (`lb://`) |
| NFR2 | Availability | Failure of one service must not crash others; gateway returns a graceful fallback (circuit breaker) |
| NFR3 | Loose coupling | No shared database; each service owns its data (database-per-service) |
| NFR4 | Location transparency | No hard-coded host/port between services; resolved via Eureka |
| NFR5 | Security | Gateway checks an API key header on all business routes; CORS restricted |
| NFR6 | Observability | Gateway logs every request with a correlation ID; Actuator health endpoints on all services |
| NFR7 | Performance | P95 < 500 ms for catalogue/inventory reads under normal load |
| NFR8 | Maintainability | REST + JSON, consistent error format, independent build per module |
| NFR9 | Compliance | Rx enforcement; expired batches never allocated |

### 1.6 Use Case Summary

```
Customer ──► Browse catalogue ──► Place order ──► Track order ──► Cancel order
Pharmacist ─► Manage catalogue ──► Verify Rx orders ──► Update order status
Warehouse ──► Add batch ──► View low-stock / near-expiry
Procurement ► Register supplier ──► Raise PO ──► Receive PO (stock auto-added)
```

### 1.7 Core Workflow — Place Order

1. Client → `POST /api/orders` (through Gateway).
2. Gateway checks `X-API-KEY`, adds `X-Correlation-Id`, routes to `lb://ORDER-SERVICE`.
3. Order Service → Medicine Catalog (`GET /api/medicines/{id}`) for each item: existence, price, Rx flag.
4. If any item is Rx and no `prescriptionRef` → **400 Rejected**.
5. Order Service → Inventory (`POST /api/inventory/reserve`) — FEFO allocation across non-expired batches.
6. Insufficient stock → **409**, nothing reserved (all-or-nothing). Otherwise order saved as `CONFIRMED` with total amount.

---

## Phase 2 — Microservice Identification and Service Discovery

### 2.1 Decomposition Strategy

Services were identified using **Domain-Driven Design — decompose by business capability / bounded context**.
Each bounded context has its own data, its own team-sized responsibility, and a clear API.

| Bounded context | Microservice | Port | Owns data | Key responsibility |
|-----------------|--------------|------|-----------|--------------------|
| Catalogue | `medicine-catalog-service` | 8081 | `medicine` table | Master data for drugs |
| Stock | `inventory-service` | 8082 | `stock_batch` table | Batch/expiry stock, FEFO reservation |
| Sales / Fulfilment | `order-service` | 8083 | `orders`, `order_item` | Order lifecycle orchestration |
| Procurement | `supplier-service` | 8084 | `supplier`, `purchase_order` | Suppliers, POs, goods receipt |
| Infrastructure | `discovery-server` (Eureka) | 8761 | registry (in-memory) | Service registry |
| Infrastructure | `api-gateway` | 8080 | — | Routing, security, resilience |

### 2.2 Architecture Diagram

```
                     ┌────────────────────────────┐
  Web / Mobile  ───► │  API GATEWAY  :8080         │  API-key filter, CORS, logging,
  Postman            │  Spring Cloud Gateway       │  retry, circuit breaker, lb://
                     └──────────────┬─────────────┘
                                    │  (looks up instances)
                     ┌──────────────▼─────────────┐
                     │ DISCOVERY SERVER :8761     │ ◄── all services register + heartbeat
                     │ Netflix Eureka             │
                     └──────────────┬─────────────┘
          ┌───────────────┬─────────┴───────┬────────────────┐
          ▼               ▼                 ▼                ▼
 ┌──────────────┐ ┌──────────────┐ ┌──────────────┐ ┌──────────────┐
 │ MEDICINE-    │ │ INVENTORY-   │ │ ORDER-       │ │ SUPPLIER-    │
 │ CATALOG 8081 │ │ SERVICE 8082 │ │ SERVICE 8083 │ │ SERVICE 8084 │
 │  [H2 db]     │ │  [H2 db]     │ │  [H2 db]     │ │  [H2 db]     │
 └──────▲───────┘ └──────▲───────┘ └──┬────────┬──┘ └──────┬───────┘
        │                │            │        │           │
        └────────────────┼────────────┘        │           │
                         └─────────────────────┘           │
                         ▲     (lb:// via Eureka)          │
                         └─────────────────────────────────┘
```

Inter-service calls (all by **logical service name**, never host:port):

| Caller | Callee | Purpose |
|--------|--------|---------|
| order-service | medicine-catalog-service | validate item, price, Rx flag |
| order-service | inventory-service | reserve / release stock |
| supplier-service | medicine-catalog-service | validate medicine in PO |
| supplier-service | inventory-service | add received batch |

### 2.3 Service Discovery Design

* **Pattern:** Client-side discovery with a **service registry** (Netflix Eureka).
* **Registration:** each service includes `spring-cloud-starter-netflix-eureka-client` and registers under its
  `spring.application.name` (e.g. `ORDER-SERVICE`) on start-up; it renews a heartbeat every 30 s.
* **Discovery:** callers use a `@LoadBalanced RestTemplate`; a URL such as
  `http://INVENTORY-SERVICE/api/inventory/reserve` is resolved by **Spring Cloud LoadBalancer** to one healthy instance (round-robin).
* **Health:** instances that stop sending heartbeats are evicted; Actuator `/actuator/health` exposes status.
* **Scaling demo:** start a second inventory instance with `--server.port=8092` → both appear in the Eureka
  dashboard and traffic is balanced across them with no configuration change.

Discovery server configuration (`discovery-server/application.yml`):

```yaml
server.port: 8761
eureka:
  client:
    register-with-eureka: false   # the registry does not register with itself
    fetch-registry: false
  server:
    enable-self-preservation: false   # dev only: evict dead instances quickly
```

Client configuration (every business service):

```yaml
eureka:
  client:
    service-url.defaultZone: http://localhost:8761/eureka/
  instance:
    prefer-ip-address: true
```

---

## Phase 3 — API Gateway Configuration

### 3.1 Responsibilities

| Concern | How it is implemented |
|---------|-----------------------|
| Single entry point | All clients call `http://localhost:8080/api/...` |
| Dynamic routing | Route URIs use `lb://SERVICE-NAME` — resolved through Eureka |
| Load balancing | Spring Cloud LoadBalancer (round-robin) |
| Authentication | `ApiKeyAuthFilter` (global) — requires `X-API-KEY` on `/api/**` |
| Tracing / logging | `LoggingFilter` (global) — adds `X-Correlation-Id`, logs method, path, status, latency |
| Resilience | `CircuitBreaker` filter (Resilience4j) per route with fallback to `/fallback/{service}` |
| Retry | `Retry` filter on idempotent GETs (3 attempts on 502/503) |
| Response headers | `AddResponseHeader X-Gateway: epharma-gateway` |
| CORS | Global CORS config allowing the front-end origin |

### 3.2 Route Table

| Route ID | Predicate (Path) | Target URI | Filters |
|----------|------------------|------------|---------|
| medicine-catalog | `/api/medicines/**` | `lb://MEDICINE-CATALOG-SERVICE` | CircuitBreaker, Retry |
| inventory | `/api/inventory/**` | `lb://INVENTORY-SERVICE` | CircuitBreaker, Retry |
| orders | `/api/orders/**` | `lb://ORDER-SERVICE` | CircuitBreaker |
| suppliers | `/api/suppliers/**`, `/api/purchase-orders/**` | `lb://SUPPLIER-SERVICE` | CircuitBreaker |

Default filters on every route: `AddResponseHeader=X-Gateway, epharma-gateway` and `DedupeResponseHeader` (CORS).
Global filters (Java): `LoggingFilter` (order 0) and then `ApiKeyAuthFilter` (order 1).
Live route table: `GET http://localhost:8080/actuator/gateway/routes`.

Example route (from `application.yml`):

```yaml
spring.cloud.gateway.server.webflux.routes:
  - id: orders
    uri: lb://ORDER-SERVICE            # resolved through Eureka, load-balanced
    predicates:
      - Path=/api/orders/**
    filters:
      - name: CircuitBreaker
        args:
          name: orderCB
          fallbackUri: forward:/fallback/order-service
```

Full configuration: `api-gateway/src/main/resources/application.yml`.

### 3.3 Request Flow Through the Gateway

```
Client ─► [LoggingFilter: add X-Correlation-Id] ─► [ApiKeyAuthFilter: 401 if key missing/wrong]
       ─► Route predicate match (/api/orders/**) ─► CircuitBreaker ─► lb://ORDER-SERVICE
       ─► Eureka lookup ─► chosen instance ─► response ─► AddResponseHeader ─► Client
If the service is down/slow ─► fallback controller returns 503 JSON { service, message }.
```

---

## Testing Summary

All scenarios were run through the gateway (`test-api.ps1`) and passed:

| # | Scenario | Expected | Observed |
|---|----------|----------|----------|
| 1 | All services start | 5 instances UP in Eureka | ✔ 5 UP |
| 2 | Request without / with wrong `X-API-KEY` | 401 from gateway | ✔ 401 `Missing X-API-KEY header` / `Invalid API key` |
| 3 | Browse catalogue | 200 + `X-Correlation-Id`, `X-Gateway` headers | ✔ |
| 4 | OTC order for 350 × Dolo 650 | 201 CONFIRMED; FEFO uses the near-expiry batch (300) first, then 50 from the next; expired batch untouched | ✔ total ₹750.00 |
| 5 | Rx drug without prescription | 400 | ✔ `Prescription required for [Augmentin 625]` |
| 6 | Rx drug with `prescriptionRef` | 201 CONFIRMED | ✔ |
| 7 | Quantity above stock | 409, other lines not reserved | ✔ `requested 9999, available 800`; medicine 5 stock unchanged |
| 8 | CONFIRMED → PACKED → cancel | stock released | ✔ Dolo 650 back to 800 |
| 9 | Invalid transition CANCELLED → SHIPPED | 409 | ✔ |
| 10 | Raise PO + receive goods | new batch in inventory | ✔ Cetzine 60 → 560 (incl. 10 released by cancel) |
| 11 | Low-stock / near-expiry alerts | Atorva 10 low; Dolo batches near expiry | ✔ |
| 12 | Second inventory instance on :8092 | gateway alternates instances | ✔ 8092, 8082, 8092, 8082 … |
| 13 | All inventory instances stopped | 503 fallback JSON | ✔ `inventory-service is temporarily unavailable` |

## Future Enhancements

Config Server for centralised config, JWT/OAuth2 (Keycloak) at the gateway, Kafka events for order/stock
updates, Redis rate limiting, Zipkin distributed tracing, Docker Compose / Kubernetes deployment.
