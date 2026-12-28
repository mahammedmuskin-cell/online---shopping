# Online Shopping Application — Java Spring Boot Microservices

A complete, working **Online Shopping Application** built using **Java 21**, **Spring Boot 3.5.16**, **Spring Cloud 2025.0.3**, **MySQL 8.0**, **Netflix Eureka**, **OpenFeign**, **Spring Cloud Gateway (WebFlux)**, **Swagger/OpenAPI**, and **Docker Compose** as an academic college mini-project.

---

## 1. Project Overview

This application breaks an e-commerce backend into independent, loosely coupled microservices where each business domain owns its own MySQL database and communicates over HTTP/REST through Eureka service discovery and a centralized API Gateway.

---

## 2. Project Objectives

- Design and implement a modular microservices architecture instead of a single monolith.
- Enforce the **Database-per-Service** pattern (`user_db`, `product_db`, `order_db`, `payment_db`).
- Enable dynamic service registration and discovery using **Netflix Eureka**.
- Implement declarative inter-service communication with **Spring Cloud OpenFeign**.
- Handle distributed consistency cleanly using **saga-style stock reservation and compensation**.
- Provide a single entry point with **Spring Cloud Gateway (WebFlux)**, centralized CORS, and sanitized error handling.
- Containerize and orchestrate the entire stack using multi-stage **Dockerfiles** and **Docker Compose**.

---

## 3. Technologies Used

| Category | Technology / Version |
|---|---|
| Language & Runtime | Java 21 |
| Frameworks | Spring Boot `3.5.16`, Spring Cloud `2025.0.3` (*Northfields*) |
| Build Tool | Maven (`3.10.3`) |
| Persistence | Spring Data JPA, Hibernate, MySQL `8.0` |
| Service Discovery & Routing | Spring Cloud Netflix Eureka, Spring Cloud Gateway (`webflux`), LoadBalancer |
| Inter-Service HTTP | Spring Cloud OpenFeign |
| Security & Validation | Spring Security (`BCryptPasswordEncoder`), Jakarta Bean Validation |
| API Docs & Monitoring | Springdoc OpenAPI / Swagger UI (`2.10.3`), Spring Boot Actuator |
| Testing | JUnit 5, MockMvc, WebTestClient, Mockito, H2 (test scope), Postman |
| Containerization | Docker Multi-Stage Builds, Docker Compose |

---

## 4. Microservices Architecture & Service Ports

| Service | Folder | Host Port | Database | Eureka ID | Responsibility |
|---|---|---:|---|---|---|
| **Eureka Server** | `eureka-server/` | `8761` | — | — | Central service registry & discovery dashboard |
| **API Gateway** | `api-gateway/` | `8080` | — | `API-GATEWAY` | Single entry point, routing (`lb://`), CORS, error handling |
| **User Service** | `user-service/` | `8081` | `user_db` | `USER-SERVICE` | Customer registration, BCrypt password hashing, profile CRUD |
| **Product Service** | `product-service/` | `8082` | `product_db` | `PRODUCT-SERVICE` | Product catalog, search/category filters, stock reduce/restore |
| **Order Service** | `order-service/` | `8083` | `order_db` | `ORDER-SERVICE` | Order creation, validation, status lifecycle, stock compensation |
| **Payment Service** | `payment-service/` | `8084` | `payment_db` | `PAYMENT-SERVICE` | Academic simulated payments (`UPI`, `CARD`, `NET_BANKING`, `CASH_ON_DELIVERY`) |
| **MySQL 8.0 (Docker)** | `database/` | `3307` (`3306` internal) | All 4 DBs | — | Persistent database container (`online_shopping_mysql_data` volume) |

Detailed diagrams (Mermaid flowcharts & sequence diagrams): [docs/architecture.md](docs/architecture.md).

---

## 5. Request Flow & Workflows

### Request Flow Through API Gateway
1. Client sends an HTTP request to `http://localhost:8080/...` (for example `/products`, `/orders`, `/payments`, `/users`).
2. **API Gateway** matches the path predicate, queries **Eureka Server** (`8761`), and forwards the request via `lb://SERVICE-NAME` preserving the original path, query parameters, HTTP method, and JSON body.

### Order & Simulated Payment Workflow
1. **Place Order (`POST /orders`):** Order Service verifies the customer in `USER-SERVICE`, checks price & stock in `PRODUCT-SERVICE`, reserves stock via `PUT /products/{id}/reduce-stock`, calculates totals using `BigDecimal`, and persists the order as `PENDING_PAYMENT`. If a later item fails, earlier reservations are restored automatically (saga compensation).
2. **Simulated Payment (`POST /payments`):** Payment Service reads the authoritative order amount and status from `ORDER-SERVICE`, creates a `PENDING` attempt with a simulated reference (`SIM-PAY-...`), and notifies `ORDER-SERVICE` via `PUT /orders/{id}/payment-status`:
   - `simulateFailure = false` → Payment becomes `SUCCESS`; Order becomes `CONFIRMED`.
   - `simulateFailure = true` → Payment becomes `FAILED`; Order becomes `PAYMENT_FAILED` and reserved stock is restored **once** in `PRODUCT-SERVICE`.
   - **Academic Disclaimer:** No real payment gateway is called, no real money is transferred, and no card numbers/CVVs/PINs are collected or stored.

---

## 6. Database Design & Environment Variables

SQL scripts live in `database/`:
- `create_databases.sql` — Creates `user_db`, `product_db`, `order_db`, `payment_db`.
- `user_schema.sql` — `users` table (`id`, `name`, `email` unique, BCrypt `password`, `phone`, `address`, timestamps).
- `product_schema.sql` — `products` table (`price >= 0`, `quantity >= 0`) + 6 sample demonstration products.
- `order_schema.sql` — `orders` and `order_items` tables with foreign key cascade and indexes.
- `payment_schema.sql` — `payments` table with `success_order_id` unique guard preventing duplicate successful payments per order.

Credentials are read from environment variables (`DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD`, `EUREKA_URI`) — see `.env.example`. Never commit `.env` or real passwords.

---

## 7. API Endpoint Overview

Full endpoint reference with sample JSON payloads: [docs/api-endpoints.md](docs/api-endpoints.md).

- **Users (`/users/**`):** `POST /users/register`, `GET /users`, `GET /users/{id}`, `PUT /users/{id}`, `DELETE /users/{id}`, `GET /users/search?name=`
- **Products (`/products/**`):** `POST /products`, `GET /products`, `GET /products/{id}`, `PUT /products/{id}`, `DELETE /products/{id}`, `GET /products/search?name=`, `GET /products/category/{category}`
- **Orders (`/orders/**`):** `POST /orders`, `GET /orders`, `GET /orders/{id}`, `GET /orders/user/{userId}`, `PUT /orders/{id}/status`, `PUT /orders/{id}/payment-status`, `DELETE /orders/{id}`
- **Payments (`/payments/**`):** `POST /payments`, `GET /payments`, `GET /payments/{id}`, `GET /payments/order/{orderId}`

---

## 8. Option A — Running Locally (Windows PowerShell + Local MySQL 8)

### Prerequisites
- Java 21 (`JAVA_HOME` configured)
- Apache Maven 3.9+
- MySQL 8.0 running on `localhost:3306`

### Step 1: Initialize Local Databases
```powershell
Get-Content "database/create_databases.sql" | mysql -u root -p
Get-Content "database/product_schema.sql" | mysql -u root -p
Get-Content "database/user_schema.sql" | mysql -u root -p
Get-Content "database/order_schema.sql" | mysql -u root -p
Get-Content "database/payment_schema.sql" | mysql -u root -p
```

### Step 2: Set Credentials & Run Tests for Any Service
```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "YOUR_MYSQL_PASSWORD"

# Run automated tests for an individual service (uses H2 + mocked clients)
mvn -f "product-service/pom.xml" clean test
mvn -f "user-service/pom.xml" clean test
mvn -f "eureka-server/pom.xml" clean test
mvn -f "order-service/pom.xml" clean test
mvn -f "payment-service/pom.xml" clean test
mvn -f "api-gateway/pom.xml" clean test
```

### Step 3: Start Services in Order (Separate PowerShell Terminals)
```powershell
# 1. Eureka Server (wait until http://localhost:8761/actuator/health is UP)
mvn -f "eureka-server/pom.xml" spring-boot:run

# 2. User & Product Services
mvn -f "user-service/pom.xml" spring-boot:run
mvn -f "product-service/pom.xml" spring-boot:run

# 3. Order & Payment Services
mvn -f "order-service/pom.xml" spring-boot:run
mvn -f "payment-service/pom.xml" spring-boot:run

# 4. API Gateway
mvn -f "api-gateway/pom.xml" spring-boot:run
```

---

## 9. Option B — Running with Docker Compose (Recommended Full Stack)

Full guide: [docs/docker-setup.md](docs/docker-setup.md).

### Step 1: Configure `.env` (or export `DB_USERNAME` and `DB_PASSWORD`)
```powershell
Copy-Item .env.example .env
# Edit .env and set DB_PASSWORD (never commit .env)
```

### Step 2: Build & Run All 7 Containers
```powershell
# Validate Compose file
docker compose config

# Build all 6 microservice images
docker compose build

# Start MySQL, Eureka, all 4 services, and API Gateway in health-checked order
docker compose up -d

# Check container status & logs
docker compose ps
docker compose logs -f api-gateway

# Stop containers without deleting persistent MySQL data
docker compose down

# Rebuild after code edits
docker compose up -d --build
```

---

## 10. Swagger Documentation & Postman Testing

- **Aggregated Swagger UI (Gateway):** `http://localhost:8080/swagger-ui.html`
- **Direct Service Swagger UIs:**
  - User Service: `http://localhost:8081/swagger-ui.html`
  - Product Service: `http://localhost:8082/swagger-ui.html`
  - Order Service: `http://localhost:8083/swagger-ui.html`
  - Payment Service: `http://localhost:8084/swagger-ui.html`
- **Eureka Dashboard:** `http://localhost:8761`
- **Postman Collection:** Import `postman/online-shopping-collection.json` into Postman. It includes both the **API GATEWAY (8080)** folder (`gatewayBaseUrl = http://localhost:8080`) and direct folders for all services.

---

## 11. Known Limitations & Future Enhancements

### Known Limitations
- Distributed transactions across `order_db`, `product_db`, and `payment_db` use synchronous REST + saga compensation rather than 2-phase commit; if a service crashes mid-compensation, manual reconciliation via logs/status endpoints is needed.
- User Service currently uses BCrypt hashing for secure registration without JWT login/authorization enforcement on routes so academic testing remains straightforward.

### Future Enhancements
- Add JWT authentication and role-based access control (`ADMIN` / `CUSTOMER`) enforced at the API Gateway.
- Introduce asynchronous event-driven messaging (Apache Kafka or RabbitMQ) with the transactional outbox pattern for guaranteed eventual consistency.
- Add a Cart Service, Notification Service (email/SMS), and a React/Angular storefront frontend consuming `http://localhost:8080`.
