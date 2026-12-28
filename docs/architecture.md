# System Architecture — Online Shopping Microservices

This document describes the microservices architecture, inter-service communication, database-per-service isolation, and Docker Compose topology of the **Online Shopping Application**.

---

## 1. High-Level Architecture Diagram

```mermaid
flowchart TB
    Client["Client / Postman / Swagger UI"]
    Gateway["API Gateway (WebFlux)\nPort: 8080 | API-GATEWAY"]
    Eureka["Eureka Server (Discovery)\nPort: 8761 | eureka-server"]

    subgraph Business Microservices
        User["User Service\nPort: 8081 | USER-SERVICE"]
        Product["Product Service\nPort: 8082 | PRODUCT-SERVICE"]
        Order["Order Service\nPort: 8083 | ORDER-SERVICE"]
        Payment["Payment Service\nPort: 8084 | PAYMENT-SERVICE"]
    end

    subgraph MySQL 8.0 Databases
        UserDB[("user_db\nusers")]
        ProductDB[("product_db\nproducts")]
        OrderDB[("order_db\norders, order_items")]
        PaymentDB[("payment_db\npayments")]
    end

    Client -->|HTTP REST| Gateway
    Gateway -.->|Service Lookup| Eureka

    Gateway -->|/users/**| User
    Gateway -->|/products/**| Product
    Gateway -->|/orders/**| Order
    Gateway -->|/payments/**| Payment

    Order -->|OpenFeign: GET /users/id| User
    Order -->|OpenFeign: GET /products/id\nPUT reduce-stock & restore-stock| Product
    Payment -->|OpenFeign: GET /orders/id\nPUT /orders/id/payment-status| Order

    User -.->|Registers & Heartbeats| Eureka
    Product -.->|Registers & Heartbeats| Eureka
    Order -.->|Registers & Heartbeats| Eureka
    Payment -.->|Registers & Heartbeats| Eureka
    Gateway -.->|Registers & Heartbeats| Eureka

    User --> UserDB
    Product --> ProductDB
    Order --> OrderDB
    Payment --> PaymentDB
```

---

## 2. Order Placement, Payment & Compensation Sequence

```mermaid
sequenceDiagram
    autonumber
    actor Buyer as Client / Postman
    participant GW as API Gateway (:8080)
    participant Order as Order Service (:8083)
    participant User as User Service (:8081)
    participant Prod as Product Service (:8082)
    participant Pay as Payment Service (:8084)

    Buyer->>GW: POST /orders {userId, items}
    GW->>Order: Forward POST /orders
    Order->>User: Feign GET /users/{userId}
    User-->>Order: 200 OK (User exists)
    Order->>Prod: Feign GET /products/{id} (check stock & price)
    Prod-->>Order: 200 OK
    Order->>Prod: Feign PUT /products/{id}/reduce-stock
    Prod-->>Order: 200 OK (Stock reserved)
    Order-->>GW: 201 Created (PENDING_PAYMENT)
    GW-->>Buyer: 201 Created

    Buyer->>GW: POST /payments {orderId, paymentMethod, simulateFailure}
    GW->>Pay: Forward POST /payments
    Pay->>Order: Feign GET /orders/{orderId}
    Order-->>Pay: 200 OK (PENDING_PAYMENT, totalAmount)

    alt simulateFailure == false
        Pay->>Order: Feign PUT /orders/{id}/payment-status {SUCCESS}
        Order-->>Pay: 200 OK (CONFIRMED)
        Pay-->>GW: 201 Created (SUCCESS)
    else simulateFailure == true
        Pay->>Order: Feign PUT /orders/{id}/payment-status {FAILED}
        Order->>Prod: Feign PUT /products/{id}/restore-stock
        Prod-->>Order: 200 OK (Stock restored)
        Order-->>Pay: 200 OK (PAYMENT_FAILED)
        Pay-->>GW: 201 Created (FAILED)
    end
```

---

## 3. Docker Compose Network Topology

In Docker Compose (`docker-compose.yml`), all 7 containers run on a shared bridge network (`online-shopping-network`):

- **`mysql`** (`mysql:8.0`) — Internal address `mysql:3306`, exposed on host port `3307` (`3307:3306`) to avoid conflicting with a local MySQL installation on `3306`. Uses named volume `online_shopping_mysql_data` and initializes schemas from `./database/*.sql`.
- **`eureka-server`** (`8761:8761`) — Sets `EUREKA_INSTANCE_HOSTNAME=eureka-server`.
- **`user-service`** (`8081:8081`), **`product-service`** (`8082:8082`), **`order-service`** (`8083:8083`), **`payment-service`** (`8084:8084`) — Connect to MySQL at `mysql:3306` and Eureka at `http://eureka-server:8761/eureka/`.
- **`api-gateway`** (`8080:8080`) — Starts after Eureka and all four business services pass their `/actuator/health` checks.

---

## 4. Database-per-Service Design

| Database | Owner Service | Tables | Key Constraints & Indexes |
|---|---|---|---|
| `user_db` | `user-service` | `users` | `PK(id)`, `UNIQUE(email)`, `idx_users_name` |
| `product_db` | `product-service` | `products` | `PK(id)`, `UNIQUE(name)`, `CHECK(price >= 0)`, `CHECK(quantity >= 0)`, `idx_products_category`, `idx_products_name` |
| `order_db` | `order-service` | `orders`, `order_items` | `PK(id)`, `FK(order_id) ON DELETE CASCADE`, `idx_orders_user_id`, `idx_orders_status`, `idx_order_items_order_id` |
| `payment_db` | `payment-service` | `payments` | `PK(id)`, `UNIQUE(transaction_reference)`, `UNIQUE(success_order_id)`, `idx_payments_order_id`, `idx_payments_status` |
