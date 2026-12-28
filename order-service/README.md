# Order Service (`order-service`)

Independent Spring Boot microservice responsible for order placement, order lifecycle tracking, and inventory coordination in the **Online Shopping Microservices** application.

- **Port:** `8083`
- **Database:** `order_db` (MySQL 8)
- **Eureka App Name:** `ORDER-SERVICE`
- **Swagger UI:** `http://localhost:8083/swagger-ui.html`
- **Health Check:** `http://localhost:8083/actuator/health`

---

## 1. Why Order Service is a Separate Microservice

In an e-commerce platform, managing orders involves its own database (`order_db`), business rules (totals, status lifecycle), and orchestration across other domains. Keeping it independent lets you:
- Scale order processing separately from browsing (`product-service`) or profiles (`user-service`).
- Isolate order history data in `order_db` without sharing tables with other services.
- Integrate payment verification cleanly in Phase 5 via status transitions (`PENDING_PAYMENT` → `CONFIRMED` / `PAYMENT_FAILED`).

---

## 2. How It Communicates with User Service & Product Service

Order Service uses **Spring Cloud OpenFeign** paired with **Eureka Service Discovery** — **no `localhost` URLs are hardcoded** in Java code:
- **`UserServiceClient` (`@FeignClient(name = "USER-SERVICE")`)** calls `GET /users/{id}` to verify the customer exists before accepting an order.
- **`ProductServiceClient` (`@FeignClient(name = "PRODUCT-SERVICE")`)** calls:
  - `GET /products/{id}` to fetch authoritative product name, price, and current stock.
  - `PUT /products/{id}/reduce-stock?quantity=...` to reserve stock.
  - `PUT /products/{id}/restore-stock?quantity=...` to restore stock during compensation or cancellation.

---

## 3. Stock Reservation, Cancellation & Saga Compensation

Because `order_db` and `product_db` are separate MySQL databases, a single `@Transactional` annotation cannot span both databases atomically. Order Service implements a **saga-style compensation strategy**:

1. **Upfront Validation:** Verifies the user exists and every requested product has sufficient stock (merging duplicate `productId` entries in the same order first).
2. **Order Initialization:** Creates the order in `PENDING_PAYMENT` state and calculates subtotals and `totalAmount` using `BigDecimal`.
3. **Stock Reservation & Compensation:** Reserves stock item-by-item in `PRODUCT-SERVICE`. If a later item fails (e.g., concurrent depletion or downstream outage), all previously reserved items in the batch are automatically restored in reverse order.
4. **DB Persistence Guard:** Saves the order inside a `TransactionTemplate` local transaction. If saving to `order_db` fails after stock was reserved, all reserved stock is restored.
5. **Cancellation (`DELETE /orders/{id}`):** Restores stock for all items and transitions status to `CANCELLED`. Cancelling an already-`CANCELLED` order returns `409 Conflict` so stock is never restored twice.

### Remaining Consistency Limitations (Good to Know for Viva)
- If `PRODUCT-SERVICE` crashes *mid-compensation* or *mid-cancellation* after restoring some items, manual reconciliation or an outbox/message-broker retry queue (such as Kafka/RabbitMQ) would be needed in production.
- Between checking `GET /products/{id}` and calling `reduce-stock`, concurrent buyers may reduce stock; `PRODUCT-SERVICE` catches that with `409 Conflict`, triggering compensation in `order-service`.

---

## 4. Database Structure (`order_db`)

- **`orders` table:** `id` (PK), `user_id` (indexed), `order_date`, `total_amount` (`DECIMAL(12,2)`), `status` (indexed), `created_at`, `updated_at`.
- **`order_items` table:** `id` (PK), `order_id` (FK → `orders.id`, `ON DELETE CASCADE`), `product_id`, `product_name`, `quantity`, `price`, `subtotal`.

---

## 5. Beginner-Friendly Explanation of Every Java Class

- **`OrderServiceApplication.java`** — Boots Spring Boot on port `8083` and enables OpenFeign clients (`@EnableFeignClients`) + Eureka registration.
- **`entity/Order.java`, `OrderItem.java`, `OrderStatus.java`** — JPA entities for `orders` and `order_items`, plus the `OrderStatus` enum (`PENDING_PAYMENT`, `CONFIRMED`, `PAYMENT_FAILED`, `CANCELLED`) enforcing valid state transitions (`canTransitionTo`).
- **`repository/OrderRepository.java`** — Spring Data JPA repository providing CRUD and `findByUserIdOrderByOrderDateDesc`.
- **`client/UserServiceClient.java` & `ProductServiceClient.java`** — Feign interfaces that look up `USER-SERVICE` and `PRODUCT-SERVICE` via Eureka.
- **`config/FeignConfig.java` & `OpenApiConfig.java`** — Translates downstream HTTP errors (`404`, `409`, `400`, `5xx`) into clean domain exceptions and configures Swagger UI.
- **`dto/*`** — Separates API contracts (`OrderRequest`, `OrderItemRequest`, `OrderStatusUpdateRequest`, `OrderResponse`, `OrderItemResponse`, `UserDto`, `ProductDto`, `ErrorResponse`).
- **`exception/*`** — Custom exceptions (`ResourceNotFoundException`, `InsufficientStockException`, `InvalidOrderStateException`, `ServiceCommunicationException`) handled centrally by `GlobalExceptionHandler`.
- **`service/OrderService.java` & `OrderServiceImpl.java`** — Core order orchestration, `BigDecimal` calculations, stock reservation, cancellation, and compensation.
- **`controller/OrderController.java`** — Exposes the `/orders` REST APIs.

---

## 6. REST API Endpoints

| Method | Endpoint | Description | Success Status |
|---|---|---|---|
| `POST` | `/orders` | Place a new order (`PENDING_PAYMENT`) | `201 Created` |
| `GET` | `/orders` | View all orders | `200 OK` |
| `GET` | `/orders/{id}` | View order by ID | `200 OK` |
| `GET` | `/orders/user/{userId}` | View orders by user ID | `200 OK` |
| `PUT` | `/orders/{id}/status` | Update order status | `200 OK` |
| `DELETE` | `/orders/{id}` | Cancel order & restore stock | `200 OK` |

---

## 7. Running & Testing (Windows PowerShell)

```powershell
# 1. Initialize order_db (first time only)
Get-Content "..\database\order_schema.sql" | mysql -u root -p

# 2. Run isolated automated tests (mocked Feign clients + H2 DB)
mvn -f "pom.xml" test

# 3. Start Order Service (after Eureka, Product, and User services are UP)
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "YOUR_MYSQL_PASSWORD"
mvn -f "pom.xml" spring-boot:run
```
