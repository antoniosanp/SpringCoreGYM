# Running & Verifying the Application

## 1. Start Infrastructure (PostgreSQL & Prometheus)

```bash
docker compose up -d
```

Database schema migrations (`V1__init_schema.sql`, `V2__create_revoked_tokens.sql`) are managed automatically by **Flyway** on application startup across `dev`, `test`, and `prod`. If resetting local Docker volumes from scratch:

```bash
docker compose down -v && docker compose up -d
```

## 2. Environment Variables (`.env`)

All sensitive values and environment-specific settings are read from `.env` (excluded via `.gitignore` — never commit real secrets):

- **Database & Flyway:** `DEV_DB_*`, `TEST_DB_*`, `PROD_DB_*`, `PROD_FLYWAY_URL` (Session Mode port `5432` for PostgreSQL/Supabase advisory locks), `FLYWAY_ENABLED`, `FLYWAY_BASELINE_ON_MIGRATE`, `FLYWAY_BASELINE_VERSION`.
- **JWT & Token Blacklist:** `JWT_SECRET` (`<at-least-32-byte-hs256-secret>`), `JWT_ACCESS_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS`, `BLACKLIST_CLEANUP_CRON`.
- **Brute-Force Protection:** `BRUTE_FORCE_MAX_ATTEMPTS` (default `3`), `BRUTE_FORCE_LOCK_DURATION_MINUTES` (default `5`), `BRUTE_FORCE_MAX_TRACKED_USERS`.
- **CORS Policy:** `CORS_ALLOWED_ORIGINS`, `CORS_ALLOWED_METHODS`, `CORS_ALLOWED_HEADERS`, `CORS_EXPOSED_HEADERS`, `CORS_ALLOW_CREDENTIALS`, `CORS_MAX_AGE_SECONDS`.

## 3. Run Tests & Start the App

```bash
# Run unit and Testcontainers PostgreSQL integration tests
mvn clean test

# Start application (uses SPRING_PROFILES_ACTIVE from .env, default: dev)
mvn spring-boot:run

# Or specify a profile explicitly (dev | test | prod)
SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run
SPRING_PROFILES_ACTIVE=test mvn spring-boot:run
SPRING_PROFILES_ACTIVE=prod mvn spring-boot:run
```

---

## 4. Security, JWT Flow & REST Endpoints

- **Swagger UI:** http://localhost:8080/swagger-ui/index.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs

### Authentication & Security Model
- **Credential Generation & Salted Hashing:** Trainee/Trainer registration generates `FirstName.LastName` (appending a sequential serial number on collision) and a 10-character alphanumeric password. The raw password is returned once in the registration response while only its salted **BCrypt** hash is stored in PostgreSQL.
- **Bearer JWT Pair & Single-Use Refresh Rotation:** Registration and `POST /api/v1/auth/login` issue a short-lived `accessToken` and a single-use `refreshToken` (returned in the JSON payload and `Authorization: Bearer <accessToken>` header). Calling `POST /api/v1/auth/refresh` blacklists the consumed refresh token in `revoked_tokens` and issues a fresh pair.
- **Logout & Scheduled Blacklist Cleanup:** `POST /api/v1/auth/logout` revokes the current Bearer `accessToken` (and optional `X-Refresh-Token` header) in PostgreSQL. A `@Scheduled` background job periodically purges expired entries from `revoked_tokens`.
- **Brute-Force Protector:** 3 consecutive unsuccessful login attempts block the username for 5 minutes (`429 Too Many Requests` with `Retry-After`).
- **Access Control:** All `/api/v1/**` endpoints require `Authorization: Bearer <accessToken>`, except `POST /api/v1/trainees`, `POST /api/v1/trainers`, `POST /api/v1/auth/login`, and `POST /api/v1/auth/refresh`.

| Method | Endpoint | Auth |
| :--- | :--- | :--- |
| `POST` | `/api/v1/trainees` | Public (issues initial JWT pair) |
| `POST` | `/api/v1/trainers` | Public (issues initial JWT pair) |
| `POST` | `/api/v1/auth/login` | Public (issues JWT pair) |
| `POST` | `/api/v1/auth/refresh` | Public (rotates single-use refresh token) |
| `POST` | `/api/v1/auth/logout` | Bearer JWT |
| `PUT` | `/api/v1/auth/login` | Bearer JWT (owner only) |
| `GET` | `/api/v1/trainees/{username}` | Bearer JWT (owner only) |
| `PUT` | `/api/v1/trainees/{username}` | Bearer JWT (owner only) |
| `DELETE` | `/api/v1/trainees/{username}` | Bearer JWT (owner only) |
| `PATCH` | `/api/v1/trainees/{username}/status` | Bearer JWT (owner only) |
| `GET` | `/api/v1/trainees/{username}/unassigned-trainers` | Bearer JWT (owner only) |
| `PUT` | `/api/v1/trainees/{username}/trainers` | Bearer JWT (owner only) |
| `GET` | `/api/v1/trainees/{username}/trainings` | Bearer JWT (owner only) |
| `GET` | `/api/v1/trainers/{username}` | Bearer JWT (owner only) |
| `PUT` | `/api/v1/trainers/{username}` | Bearer JWT (owner only) |
| `PATCH` | `/api/v1/trainers/{username}/status` | Bearer JWT (owner only) |
| `GET` | `/api/v1/trainers/{username}/trainings` | Bearer JWT (owner only) |
| `POST` | `/api/v1/trainings` | Bearer JWT |
| `GET` | `/api/v1/training-types` | Bearer JWT |

---

## 5. Actuator & Health Endpoints

- **Actuator Index:** http://localhost:8080/actuator
- **Full Health Check:** http://localhost:8080/actuator/health
- **Custom Health Indicators:**
  - http://localhost:8080/actuator/health/trainingTypeCatalog
  - http://localhost:8080/actuator/health/gymDomain
  - http://localhost:8080/actuator/health/jvmMemory
- **Info:** http://localhost:8080/actuator/info
- **Metrics (JSON):** http://localhost:8080/actuator/metrics

---

## 6. Prometheus & Sample Queries

- **App Scrape Endpoint:** http://localhost:8080/actuator/prometheus
- **Prometheus UI:** http://localhost:9091
- **Scrape Target Status:** http://localhost:9091/targets

Paste any of these queries into http://localhost:9091/query:

```promql
gym_trainees_active
```
```promql
gym_trainers_active
```
```promql
gym_users_registered_total
```
```promql
sum by (role) (gym_users_registered_total)
```
```promql
gym_auth_login_attempts_total
```
```promql
increase(gym_auth_login_attempts_total{outcome="failure"}[5m])
```
```promql
gym_auth_password_changes_total
```
```promql
gym_trainees_deleted_total
```
```promql
sum by (type) (gym_trainings_scheduled_total)
```
```promql
gym_trainings_duration_minutes_sum / gym_trainings_duration_minutes_count
```
```promql
rate(gym_trainings_creation_duration_seconds_sum[5m]) / rate(gym_trainings_creation_duration_seconds_count[5m])
```
```promql
sum by (uri, method, status) (rate(http_server_requests_seconds_count{uri=~"/api/.*"}[5m]))
```
