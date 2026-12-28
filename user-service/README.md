# User Service (`user-service`)

Independent Spring Boot microservice for customer registration and profile management in the **Online Shopping Microservices** application.

- **Port:** `8081`
- **Database:** `user_db` (MySQL 8)
- **Swagger UI:** `http://localhost:8081/swagger-ui.html`
- **Health Check:** `http://localhost:8081/actuator/health`

---

## Beginner-Friendly Explanation of Every Java File

1. **`UserServiceApplication.java`** — Starts the Spring Boot application and embedded Tomcat server on port `8081`.
2. **`entity/User.java`** — Defines the `users` table in MySQL (`id`, `name`, `email`, `password`, `phone`, `address`, `createdAt`, `updatedAt`). Uses `@PrePersist` and `@PreUpdate` to manage timestamps automatically, and `@JsonIgnore` on `password` as a safety guard.
3. **`repository/UserRepository.java`** — Spring Data JPA interface that generates SQL queries for `users`, including duplicate email checks (`existsByEmailIgnoreCase`) and name search (`findByNameContainingIgnoreCase`).
4. **`dto/UserRegistrationRequest.java`** — Validates incoming registration JSON (`@NotBlank`, `@Email`, `@Size`, and `@Pattern` for 10–15 digit phone numbers).
5. **`dto/UserUpdateRequest.java`** — Validates incoming profile updates; allows updating profile details with or without changing the password.
6. **`dto/UserResponse.java`** — Outgoing response object returned by controllers. Intentionally excludes `password` so hashed or raw passwords are never returned in API responses.
7. **`dto/MessageResponse.java` & `dto/ErrorResponse.java`** — Consistent JSON structures for delete confirmations and error payloads.
8. **`exception/ResourceNotFoundException.java` & `DuplicateResourceException.java`** — Custom runtime exceptions mapped to HTTP `404` and `409`.
9. **`exception/GlobalExceptionHandler.java`** — `@RestControllerAdvice` class that catches exceptions globally and returns clean JSON errors with proper HTTP status codes (`400`, `404`, `409`, `500`).
10. **`config/SecurityConfig.java`** — Configures `BCryptPasswordEncoder` for one-way password hashing and stateless REST security rules allowing `/users/**` and Swagger UI endpoints.
11. **`config/OpenApiConfig.java`** — Configures Swagger/OpenAPI metadata for the User Service API.
12. **`service/UserService.java` & `service/impl/UserServiceImpl.java`** — Business logic layer using constructor injection: normalizes emails, rejects duplicate emails, hashes passwords with BCrypt, and maps entities to `UserResponse`.
13. **`controller/UserController.java`** — Exposes the `/users/**` REST endpoints.

---

## REST API Endpoints & Examples

| Method | Endpoint | Description | Success Status |
|---|---|---|---|
| `POST` | `/users/register` | Register a new user | `201 Created` |
| `GET` | `/users` | List all users | `200 OK` |
| `GET` | `/users/{id}` | Get user by ID | `200 OK` |
| `PUT` | `/users/{id}` | Update user by ID | `200 OK` |
| `DELETE` | `/users/{id}` | Delete user by ID | `200 OK` |
| `GET` | `/users/search?name={name}` | Search users by name | `200 OK` |

### PowerShell API Examples

```powershell
# 1. Register User
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/users/register" `
  -ContentType "application/json" `
  -Body '{"name":"Aarav Sharma","email":"aarav@example.com","password":"Password@123","phone":"+919876543210","address":"42 MG Road, Bengaluru"}'

# 2. Get All Users
Invoke-RestMethod -Uri "http://localhost:8081/users"

# 3. Get User by ID
Invoke-RestMethod -Uri "http://localhost:8081/users/1"

# 4. Search Users by Name
Invoke-RestMethod -Uri "http://localhost:8081/users/search?name=Aarav"

# 5. Update User
Invoke-RestMethod -Method Put -Uri "http://localhost:8081/users/1" `
  -ContentType "application/json" `
  -Body '{"name":"Aarav Kumar","email":"aarav@example.com","phone":"9876543210","address":"101 Indiranagar, Bengaluru"}'

# 6. Delete User
Invoke-RestMethod -Method Delete -Uri "http://localhost:8081/users/1"
```

---

## Running Locally (Windows PowerShell)

```powershell
# 1. Ensure user_db exists
Get-Content "..\database\user_schema.sql" | mysql -u root -p

# 2. Set MySQL credentials (without hardcoding)
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "YOUR_MYSQL_PASSWORD"

# 3. Run automated tests
mvn clean test

# 4. Start User Service on port 8081
mvn spring-boot:run
```
