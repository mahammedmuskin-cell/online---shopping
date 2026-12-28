# Payment Service (`payment-service`)

Academic **simulated** payment processing microservice for the **Online Shopping Microservices** application.

- **Port:** `8084`
- **Database:** `payment_db` (MySQL 8)
- **Eureka App Name:** `PAYMENT-SERVICE`
- **Swagger UI:** `http://localhost:8084/swagger-ui.html`
- **Health Check:** `http://localhost:8084/actuator/health`

> **Academic Simulation Notice:** This service **does not** connect to real banks, UPI providers, or card gateways, and **does not** transfer real money. It **never** collects or stores card numbers, CVVs, PINs, passwords, or banking credentials.

---

## 1. Architecture & Responsibilities

- Accepts simulated payment requests (`UPI`, `CARD`, `NET_BANKING`, `CASH_ON_DELIVERY`).
- Looks up `ORDER-SERVICE` dynamically through **Eureka + Spring Cloud OpenFeign** (no hardcoded `localhost:8083`).
- Reads the authoritative order total and status directly from `ORDER-SERVICE` (never trusts a client-supplied amount).
- Coordinates simulated **success** (`CONFIRMED`) and simulated **failure** (`PAYMENT_FAILED` + automatic stock restoration in `PRODUCT-SERVICE` via `ORDER-SERVICE`).
- Persists all payment attempts in `payment_db.payments` with clearly simulated references (`SIM-PAY-...`).

---

## 2. Database Design (`payment_db.payments`)

| Column | Type | Notes |
|---|---|---|
| `id` | `BIGINT` (PK, Auto Increment) | Payment attempt ID |
| `order_id` | `BIGINT` (Indexed) | Target order ID |
| `amount` | `DECIMAL(12,2)` | Authoritative order amount (`>= 0`) |
| `payment_method` | `VARCHAR(30)` | `UPI`, `CARD`, `NET_BANKING`, `CASH_ON_DELIVERY` |
| `payment_status` | `VARCHAR(20)` (Indexed) | `PENDING`, `SUCCESS`, `FAILED` |
| `transaction_reference` | `VARCHAR(64)` (Unique) | Simulated reference (`SIM-PAY-...`) |
| `failure_reason` | `VARCHAR(500)` | Populated on failure |
| `success_order_id` | `BIGINT` (Unique, Nullable) | Populated only on `SUCCESS`, enforcing at most 1 successful payment per order at the DB level |
| `created_at` / `updated_at` | `DATETIME` | Managed timestamps |

---

## 3. Simulated Success & Failure Workflows

### Simulated Success (`simulateFailure: false`)
1. Verify no `SUCCESS` payment already exists for `orderId`.
2. Call `ORDER-SERVICE` `GET /orders/{id}` and verify status is `PENDING_PAYMENT`.
3. Persist a `PENDING` payment attempt in `payment_db`.
4. Call `ORDER-SERVICE` `PUT /orders/{id}/payment-status` with `{"paymentStatus": "SUCCESS"}` so the order transitions to `CONFIRMED` (no stock restoration).
5. If Order Service confirmation succeeds, mark payment `SUCCESS` and return `201 Created`. If Order Service fails/is unreachable, mark the attempt `FAILED` (never falsely `SUCCESS`) and return `503`/`502`/`409`.

### Simulated Failure (`simulateFailure: true`)
1. Verify order exists and status is `PENDING_PAYMENT`.
2. Persist a `PENDING` payment attempt in `payment_db`.
3. Call `ORDER-SERVICE` `PUT /orders/{id}/payment-status` with `{"paymentStatus": "FAILED"}`, which restores reserved product stock once and marks the order `PAYMENT_FAILED`.
4. Persist payment status `FAILED` with `failureReason` and return `201 Created`.

---

## 4. Distributed Transaction Limitations & Reconciliation

Because `payment_db`, `order_db`, and `product_db` are independent MySQL databases, a local `@Transactional` annotation cannot make cross-service calls atomic:
- **Mitigation implemented:** Order Service is notified *before* finalizing `PaymentStatus.SUCCESS`; `success_order_id` prevents duplicate successful payments; `ORDER-SERVICE` rejects duplicate `payment-status` or `cancel` calls (`409 Conflict`) so stock is never restored twice.
- **Reconciliation note:** If `ORDER-SERVICE` becomes unreachable mid-request, `payment_db` marks the attempt `FAILED` with a descriptive `failureReason` so an operator or scheduled job can verify the order state (`GET /orders/{id}`) and reconcile manually or retry safely.

---

## 5. REST API Endpoints & Examples

| Method | Endpoint | Description | Status Codes |
|---|---|---|---|
| `POST` | `/payments` | Create a simulated payment attempt | `201`, `400`, `404`, `409`, `502`/`503` |
| `GET` | `/payments` | List all payment attempts | `200` |
| `GET` | `/payments/{id}` | Get payment attempt by ID | `200`, `404` |
| `GET` | `/payments/order/{orderId}` | Get all attempts for an order | `200` |

### Sample Requests
```json
// Simulated Success (simulateFailure defaults to false)
{
  "orderId": 1,
  "paymentMethod": "UPI"
}

// Simulated Failure
{
  "orderId": 2,
  "paymentMethod": "CARD",
  "simulateFailure": true
}
```

---

## 6. Running & Testing (Windows PowerShell)

```powershell
# 1. Initialize payment_db (first time only)
Get-Content "..\database\payment_schema.sql" | mysql -u root -p

# 2. Run isolated automated tests (mocked OrderServiceClient + H2 DB)
mvn -f "pom.xml" test

# 3. Start Payment Service (after Eureka, Product, User, and Order services are UP)
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "YOUR_MYSQL_PASSWORD"
mvn -f "pom.xml" spring-boot:run
```

Open Swagger UI at: **`http://localhost:8084/swagger-ui.html`**
