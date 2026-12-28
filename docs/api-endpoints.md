# API Endpoints Reference — Online Shopping Microservices

All endpoints below can be accessed **through the API Gateway** at `http://localhost:8080` or directly on each service's port (`8081`–`8084`).

---

## 1. User Service (`http://localhost:8080/users` | Direct: `8081`)

| Method | Path | Description | Status Codes |
|---|---|---|---|
| `POST` | `/users/register` | Register a new user (BCrypt hashes password; never returned in response) | `201`, `400`, `409` |
| `GET` | `/users` | List all registered users (passwords omitted) | `200` |
| `GET` | `/users/{id}` | Get user profile by ID | `200`, `404` |
| `PUT` | `/users/{id}` | Update user profile details | `200`, `400`, `404`, `409` |
| `DELETE` | `/users/{id}` | Delete user by ID | `200`, `404` |
| `GET` | `/users/search?name={name}` | Search users by partial name (case-insensitive) | `200`, `400` |

**Sample Register Request (`POST /users/register`):**
```json
{
  "name": "Aarav Sharma",
  "email": "aarav.sharma@example.com",
  "password": "SecurePass@123",
  "phone": "+919876543210",
  "address": "42 MG Road, Bengaluru"
}
```

---

## 2. Product Service (`http://localhost:8080/products` | Direct: `8082`)

| Method | Path | Description | Status Codes |
|---|---|---|---|
| `POST` | `/products` | Add a new product (rejects negative price/quantity & duplicate name) | `201`, `400`, `409` |
| `GET` | `/products` | List all products | `200` |
| `GET` | `/products/{id}` | Get product by ID | `200`, `404` |
| `PUT` | `/products/{id}` | Update product details & stock | `200`, `400`, `404`, `409` |
| `DELETE` | `/products/{id}` | Delete product by ID | `200`, `404` |
| `GET` | `/products/search?name={name}` | Search products by partial name | `200`, `400` |
| `GET` | `/products/category/{category}` | Filter products by category | `200`, `400` |
| `PUT` | `/products/{id}/reduce-stock?quantity={n}` | Reserve/reduce stock (used by Order Service) | `200`, `400`, `404`, `409` |
| `PUT` | `/products/{id}/restore-stock?quantity={n}` | Restore stock on cancellation/failed payment | `200`, `400`, `404` |

**Sample Product Request (`POST /products`):**
```json
{
  "name": "Smart Fitness Watch",
  "description": "AMOLED display smartwatch with heart rate tracking",
  "category": "Electronics",
  "price": 2999.00,
  "quantity": 25,
  "imageUrl": "https://example.com/images/smartwatch.jpg"
}
```

---

## 3. Order Service (`http://localhost:8080/orders` | Direct: `8083`)

| Method | Path | Description | Status Codes |
|---|---|---|---|
| `POST` | `/orders` | Place order (`PENDING_PAYMENT`), validate user & reserve stock | `201`, `400`, `404`, `409`, `502`/`503` |
| `GET` | `/orders` | List all orders with line items | `200` |
| `GET` | `/orders/{id}` | Get order details by ID | `200`, `404` |
| `GET` | `/orders/user/{userId}` | List orders placed by a user | `200` |
| `PUT` | `/orders/{id}/status` | Transition order status (`CONFIRMED`, `PAYMENT_FAILED`, `CANCELLED`) | `200`, `400`, `404`, `409` |
| `PUT` | `/orders/{id}/payment-status` | Service-to-service payment outcome (`SUCCESS` or `FAILED` + restore stock) | `200`, `400`, `404`, `409` |
| `DELETE` | `/orders/{id}` | Cancel eligible order and restore stock | `200`, `404`, `409` |

**Sample Order Request (`POST /orders`):**
```json
{
  "userId": 1,
  "items": [
    { "productId": 1, "quantity": 2 },
    { "productId": 2, "quantity": 1 }
  ]
}
```

---

## 4. Payment Service (`http://localhost:8080/payments` | Direct: `8084`)

> Academic simulation only — no real payment gateways or card details are stored.

| Method | Path | Description | Status Codes |
|---|---|---|---|
| `POST` | `/payments` | Process simulated payment (`UPI`, `CARD`, `NET_BANKING`, `CASH_ON_DELIVERY`) | `201`, `400`, `404`, `409`, `502`/`503` |
| `GET` | `/payments` | List all simulated payment attempts | `200` |
| `GET` | `/payments/{id}` | Get payment attempt by ID | `200`, `404` |
| `GET` | `/payments/order/{orderId}` | Get payment attempts for a specific order | `200` |

**Sample Simulated Payment Request (`POST /payments`):**
```json
{
  "orderId": 1,
  "paymentMethod": "UPI",
  "simulateFailure": false
}
```

---

## 5. Swagger UI & Health Endpoints

- **Aggregated Gateway Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Direct Swagger UIs:** `8081`, `8082`, `8083`, `8084` at `/swagger-ui.html`
- **Eureka Dashboard:** `http://localhost:8761`
- **Gateway Routes Actuator:** `http://localhost:8080/actuator/gateway/routes`
- **Health Checks:** `http://localhost:<port>/actuator/health`
