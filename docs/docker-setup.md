# Docker Setup & Operations Guide

Run the complete **Online Shopping Microservices** stack (MySQL 8 + Eureka Server + 4 business services + API Gateway) with Docker Compose.

---

## 1. Prerequisites

- **Docker Desktop** installed and running (with Docker Compose v2+).
- Ports `8080`, `8081`, `8082`, `8083`, `8084`, `8761`, and `3307` free on your machine.
  - Docker MySQL maps container port `3306` → host port `3307` so it never conflicts with a local MySQL Server on `3306`.

---

## 2. Configure Environment Variables

From `online-shopping-microservices/`:

```powershell
# Option A: Create .env from template (never commit .env)
Copy-Item .env.example .env
# Edit .env and set DB_PASSWORD to a strong local password

# Option B: Export in the current PowerShell session instead of creating .env
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "YOUR_MYSQL_PASSWORD"
```

---

## 3. Useful Docker Compose Commands (Windows PowerShell)

```powershell
# Validate docker-compose.yml syntax & variable resolution
docker compose config

# Build all 6 microservice Docker images
docker compose build

# Start all 7 containers in background (respecting health-check startup order)
docker compose up -d

# Check container status and health
docker compose ps

# Follow logs (all services or a specific service)
docker compose logs -f
docker compose logs -f api-gateway
docker compose logs -f order-service

# Restart containers (preserves MySQL data)
docker compose restart

# Rebuild and restart after editing Java source code
docker compose up -d --build

# Stop containers cleanly WITHOUT deleting MySQL persistent volume
docker compose down
```

> **Warning:** Avoid `docker compose down -v` unless you intentionally want to wipe the `online_shopping_mysql_data` volume and start with a fresh database.

---

## 4. Verification URLs Once Running

- **Eureka Dashboard:** `http://localhost:8761` (confirm `USER-SERVICE`, `PRODUCT-SERVICE`, `ORDER-SERVICE`, `PAYMENT-SERVICE`, `API-GATEWAY` are `UP`)
- **API Gateway Health:** `http://localhost:8080/actuator/health`
- **API Gateway Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Gateway Endpoints:** `http://localhost:8080/users`, `/products`, `/orders`, `/payments`
- **Host MySQL Connection (optional):** `mysql -h 127.0.0.1 -P 3307 -u root -p`
