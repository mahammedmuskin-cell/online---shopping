# API Gateway (`api-gateway`)

Centralized reactive **API Gateway** built with **Spring Cloud Gateway (WebFlux)** for the **Online Shopping Microservices** application.

- **Port:** `8080`
- **Eureka App Name:** `API-GATEWAY`
- **Gateway Health:** `http://localhost:8080/actuator/health`
- **Gateway Routes Inspector:** `http://localhost:8080/actuator/gateway/routes`
- **Aggregated Swagger UI:** `http://localhost:8080/swagger-ui.html`

---

## 1. Beginner-Friendly Explanation: What is an API Gateway & Why Do Microservices Need It?

Without an API Gateway, a frontend app or mobile client would need to remember 4 different ports (`8081`, `8082`, `8083`, `8084`), handle CORS on every service, and update URLs whenever a service moves.

With **API Gateway** on port `8080`:
- **Single Entry Point:** Clients send all requests to `http://localhost:8080/...`.
- **Dynamic Routing with Eureka:** Instead of hardcoding `localhost:8081`, the Gateway routes use `lb://USER-SERVICE`, `lb://PRODUCT-SERVICE`, `lb://ORDER-SERVICE`, and `lb://PAYMENT-SERVICE`.
- **Client-Side Load Balancing (`lb://`):** Spring Cloud LoadBalancer looks up healthy instances from Eureka Server (`8761`) and distributes requests across available instances.
- **Centralized CORS & Sanitized Error Handling:** CORS headers and clean `404`/`502`/`503`/`504` JSON errors are handled consistently in one place.

---

## 2. Configured Routes

| Route ID | Incoming Path (`:8080`) | Eureka Destination | Behavior |
|---|---|---|---|
| `user-service-route` | `/users/**` | `lb://USER-SERVICE` | Preserves path, query params, headers, and HTTP methods |
| `product-service-route` | `/products/**` | `lb://PRODUCT-SERVICE` | Preserves path, query params, headers, and HTTP methods |
| `order-service-route` | `/orders/**` | `lb://ORDER-SERVICE` | Preserves path, query params, headers, and HTTP methods |
| `payment-service-route` | `/payments/**` | `lb://PAYMENT-SERVICE` | Preserves path, query params, headers, and HTTP methods |
| `*-service-docs` | `/v3/api-docs/{service}` | `lb://{SERVICE}` | Rewrites to `/v3/api-docs` for Swagger UI aggregation |

---

## 3. Error Handling (`GatewayExceptionHandler`)

`GatewayExceptionHandler` implements reactive `ErrorWebExceptionHandler` (`@Order(-2)`) and returns clean JSON without exposing stack traces or credentials:
- `404 Not Found` — Unknown route on the Gateway.
- `503 Service Unavailable` — Microservice not registered in Eureka or connection refused.
- `504 Gateway Timeout` — Downstream service timed out.
- `502 Bad Gateway` — Downstream network/communication error.
- `500 Internal Server Error` — Unexpected Gateway error.

---

## 4. Swagger / OpenAPI Aggregation

Open **`http://localhost:8080/swagger-ui.html`** to browse OpenAPI definitions for all 4 business services from the top-right Swagger dropdown:
- User Service (`8081`) → `/v3/api-docs/user-service`
- Product Service (`8082`) → `/v3/api-docs/product-service`
- Order Service (`8083`) → `/v3/api-docs/order-service`
- Payment Service (`8084`) → `/v3/api-docs/payment-service`

Direct Swagger UI URLs on ports `8081`–`8084` also continue to work as before.

> **Note:** In the aggregated Gateway Swagger UI, individual services report their own direct port (`8081`–`8084`) as the server URL unless `server.forward-headers-strategy: framework` is enabled on downstream services; you can still inspect every schema/endpoint cleanly or send requests directly to `http://localhost:8080/...` via Postman or PowerShell.

---

## 5. Starting & Testing (Windows PowerShell)

```powershell
# 1. Run automated Gateway tests (isolated with embedded mock HTTP server)
mvn -f "pom.xml" clean test

# 2. Start API Gateway (after Eureka 8761 and backend services are UP)
mvn -f "pom.xml" spring-boot:run
```

Import `../postman/online-shopping-collection.json` in Postman and use the **API GATEWAY** folder (`gatewayBaseUrl = http://localhost:8080`).
