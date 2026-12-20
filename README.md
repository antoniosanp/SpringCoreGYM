# Running & Verifying the Application

## 1. Start Infrastructure (PostgreSQL & Prometheus)

```bash
docker compose up -d
```

Migrations (`V1__init_schema.sql`, `V2__create_revoked_tokens.sql`) are applied by Flyway on startup. To reset local volumes:

```bash
docker compose down -v && docker compose up -d
```

## 2. Environment Variables (`.env`)

- **Database & Flyway:** `DEV_DB_*`, `TEST_DB_*`, `PROD_DB_*`, `PROD_FLYWAY_URL`, `FLYWAY_ENABLED`, `FLYWAY_BASELINE_ON_MIGRATE`, `FLYWAY_BASELINE_VERSION`.
- **JWT & Blacklist:** `JWT_SECRET`, `JWT_ACCESS_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS`, `BLACKLIST_CLEANUP_CRON`.
- **Brute force:** `BRUTE_FORCE_MAX_ATTEMPTS`, `BRUTE_FORCE_LOCK_DURATION_MINUTES`, `BRUTE_FORCE_MAX_TRACKED_USERS`.
- **CORS:** `CORS_ALLOWED_ORIGINS`, `CORS_ALLOWED_METHODS`, `CORS_ALLOWED_HEADERS`, `CORS_EXPOSED_HEADERS`, `CORS_ALLOW_CREDENTIALS`, `CORS_MAX_AGE_SECONDS`.

## 3. Run Tests & Start the App

```bash
# Run tests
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

### Authentication
- **Registration:** generates `FirstName.LastName` (numeric suffix on collision) and a 10-character password. The password is returned once; only its BCrypt hash is stored.
- **Tokens:** registration and `POST /api/v1/auth/login` return `accessToken` and `refreshToken`. `POST /api/v1/auth/refresh` invalidates the used refresh token and issues a new pair.
- **Logout:** `POST /api/v1/auth/logout` revokes the access token (and the optional `X-Refresh-Token` header) in `revoked_tokens`. A scheduled job deletes expired rows.
- **Brute force:** 3 failed logins block the user for 5 minutes (`429` with `Retry-After`).
- **Access:** all `/api/v1/**` endpoints require `Authorization: Bearer <accessToken>`, except registration, `POST /api/v1/auth/login` and `POST /api/v1/auth/refresh`.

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
