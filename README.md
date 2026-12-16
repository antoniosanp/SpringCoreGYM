# Running & Verifying the Application

## 1. Start Infrastructure (PostgreSQL & Prometheus)

```bash
docker compose up -d
```

If running for the first time (or resetting volumes to initialize both `gym_crm_dev` and `gym_crm_test` databases):

```bash
docker compose down -v && docker compose up -d
```

## 2. Run Tests & Start the App

```bash
# Run unit and integration tests
mvn clean test

# Start application (uses SPRING_PROFILES_ACTIVE from .env, default: dev)
mvn spring-boot:run

# Or specify a profile explicitly (dev | test | prod)
SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run
SPRING_PROFILES_ACTIVE=test mvn spring-boot:run
SPRING_PROFILES_ACTIVE=prod mvn spring-boot:run
```

*(Note: Configuration values are read from `.env`. For `prod`, ensure `src/main/resources/db/init.sql` has been applied to the target PostgreSQL/Supabase instance).*

---

## 3. Swagger UI & REST Endpoints

- **Swagger UI:** http://localhost:8080/swagger-ui/index.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs

All `/api/v1/**` endpoints require HTTP Basic Auth (`Authorization: Basic ...` or `X-Username` / `X-Password` headers), except `POST /api/v1/trainees`, `POST /api/v1/trainers`, and `/api/v1/auth/login`.

| Method | Endpoint |
| :--- | :--- |
| `POST` | `/api/v1/trainees` |
| `POST` | `/api/v1/trainers` |
| `GET` | `/api/v1/auth/login?username=...&password=...` |
| `PUT` | `/api/v1/auth/login` |
| `GET` | `/api/v1/trainees/{username}` |
| `PUT` | `/api/v1/trainees/{username}` |
| `DELETE` | `/api/v1/trainees/{username}` |
| `PATCH` | `/api/v1/trainees/{username}/status` |
| `GET` | `/api/v1/trainees/{username}/unassigned-trainers` |
| `PUT` | `/api/v1/trainees/{username}/trainers` |
| `GET` | `/api/v1/trainees/{username}/trainings` |
| `GET` | `/api/v1/trainers/{username}` |
| `PUT` | `/api/v1/trainers/{username}` |
| `PATCH` | `/api/v1/trainers/{username}/status` |
| `GET` | `/api/v1/trainers/{username}/trainings` |
| `POST` | `/api/v1/trainings` |
| `GET` | `/api/v1/training-types` |

---

## 4. Actuator & Health Endpoints

- **Actuator Index:** http://localhost:8080/actuator
- **Full Health Check:** http://localhost:8080/actuator/health
- **Custom Health Indicators:**
  - http://localhost:8080/actuator/health/trainingTypeCatalog
  - http://localhost:8080/actuator/health/gymDomain
  - http://localhost:8080/actuator/health/jvmMemory
- **Info:** http://localhost:8080/actuator/info
- **Metrics (JSON):** http://localhost:8080/actuator/metrics

---

## 5. Prometheus & Sample Queries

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
