# Eureka Server (`eureka-server`)

Central **Service Discovery** registry for the Online Shopping Microservices application.

- **Port:** `8761`
- **Eureka Dashboard:** `http://localhost:8761`
- **Health Endpoint:** `http://localhost:8761/actuator/health`

---

## Beginner-Friendly Explanation: What is Eureka?

In a microservices system, different services run on different ports (and in cloud/Docker environments, on dynamic IP addresses). Instead of hardcoding `localhost:8081` or `localhost:8082` everywhere, **Eureka acts like a live phonebook**:

1. **Eureka Server (`eureka-server`, port `8761`)** runs first and holds an in-memory registry of active services.
2. **Microservices (Eureka Clients)** such as `PRODUCT-SERVICE` and `USER-SERVICE` automatically register themselves with Eureka on startup and send periodic heartbeats every 30 seconds to confirm they are healthy.
3. **Callers (API Gateway, Order Service, etc.)** ask Eureka for a service by its logical name (for example, `PRODUCT-SERVICE`) rather than remembering hostnames and ports.

### Key Configuration Choices
- `@EnableEurekaServer` on `EurekaServerApplication` activates the Eureka registry and web dashboard.
- `register-with-eureka: false` and `fetch-registry: false` prevent the Eureka Server from trying to register itself as a client.
- `wait-time-in-ms-when-sync-empty: 0` avoids local startup delays when no peer Eureka nodes exist.

---

## Running Locally (Windows PowerShell)

```powershell
mvn -f "eureka-server/pom.xml" clean package
mvn -f "eureka-server/pom.xml" spring-boot:run
```

Then open **`http://localhost:8761`** in your browser to see registered instances (`PRODUCT-SERVICE`, `USER-SERVICE`, etc.).
