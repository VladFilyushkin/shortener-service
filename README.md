# URL Shortener

A Java learning project built around two services: a URL shortener and a click analytics service.

The project demonstrates REST APIs, Redis caching, asynchronous messaging with Kafka, transactional outbox, idempotent event processing, monitoring and local Kubernetes deployment.

## Architecture

```text
Browser
   |
   v
shortener-service
   |
   +--> PostgreSQL: links and outbox events
   |
   +--> Redis: cache and rate limiting
   |
   +--> Outbox Relay --> Kafka: link-clicks
                              |
                              v
                       analytics-service
                              |
                              v
                       PostgreSQL: analytics

shortener-service -- HTTP --> analytics-service
                    fetch click statistics

Prometheus <-- scrape metrics -- both services
     |
     v
  Grafana
```

Each service has its own PostgreSQL database.

## Technology Stack

- Java 21
- Spring Boot 4.1.1
- Spring Web and WebClient
- Spring Data JPA
- PostgreSQL
- Liquibase
- Redis
- Apache Kafka and ZooKeeper
- Spring Boot Actuator and Micrometer
- Prometheus and Grafana
- Docker Compose
- Kubernetes and minikube
- JUnit 5 and Mockito

## Features

- Create and delete short links.
- Redirect to the original URL.
- Set an optional expiration time.
- Cache link information in Redis.
- Apply request rate limiting.
- Collect click statistics asynchronously through Kafka.
- Store outgoing events using the transactional outbox pattern.
- Prevent duplicate click records using `eventId`.
- Send failed events to a dead-letter topic.
- Trace requests across services using `correlationId`.
- Expose application metrics for Prometheus.
- Display metrics in Grafana.

## Run with Docker Compose

### Requirements

- Docker Desktop with Linux containers enabled
- Docker Compose

### 1. Clone the repository


```bash
git clone https://github.com/VladFilyushkin/shortener-service.git 
cd shortener-service
```

### 2. Create the environment file

Create `.env` in the project root:

```dotenv
POSTGRES_DB=shortener_postgres

DB_USERNAME=postgres
DB_PASSWORD=replace-with-your-local-password
DB_URL=jdbc:postgresql://postgres:5432/shortener_postgres

APP_URL=http://localhost:8081

REDIS_HOST=redis
REDIS_PORT=6379
REDIS_TIMEOUT=500ms
REDIS_CONNECTION_TIMEOUT=500ms
```

Choose a local database password before starting the containers.

The database hostname is `postgres` because the application connects to PostgreSQL inside the Docker Compose network.

Redis cache entries expire after 10 minutes. This duration is configured in `CacheConfig`.

The `.env` file is excluded from Git.

### 3. Start the application

Run from the project root:

```bash
docker compose up -d --build
```

Check container status:

```bash
docker compose ps
```

View application logs:

```bash
docker compose logs -f app analytics-service
```

### Available URLs

| Component | URL |
|---|---|
| Web interface | http://localhost:8081 |
| Swagger UI | http://localhost:8081/swagger-ui/index.html |
| Shortener metrics | http://localhost:8081/actuator/prometheus |
| Analytics metrics | http://localhost:8082/actuator/prometheus |
| Failed analytics events | http://localhost:8082/api/analytics/failed |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |

The default Grafana credentials for the local setup are `admin` / `admin`.

### Stop the application

```bash
docker compose down
```

To also delete the database, Kafka, Prometheus and Grafana data stored in Compose volumes:

```bash
docker compose down -v
```

This permanently removes the data in those volumes.

### Rebuild after changing application code

```bash
docker compose up -d --build app analytics-service
```

## API

### Shortener service

Base URL: `http://localhost:8081`

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/links` | Create a short link |
| GET | `/{shortCode}` | Redirect to the original URL |
| GET | `/api/links/{shortCode}` | Get link details |
| GET | `/api/links/{shortCode}/analytics` | Get click statistics |
| DELETE | `/api/links/{shortCode}` | Delete a link |

### Analytics service

Base URL: `http://localhost:8082`

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/analytics/{shortCode}` | Get click statistics |
| GET | `/api/analytics/failed` | Get failed events saved from the dead-letter topic |

### Create a link

Bash:

```bash
curl -X POST http://localhost:8081/api/links \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://example.com","expiresAt":"2030-01-01T00:00:00Z"}'
```

PowerShell:

```powershell
$body = @{
    originalUrl = "https://example.com"
    expiresAt = "2030-01-01T00:00:00Z"
} | ConvertTo-Json

Invoke-RestMethod -Method Post -Uri "http://localhost:8081/api/links" -ContentType "application/json" -Body $body
```

The `expiresAt` field is optional. Omit it to create a link without expiration.

Dates sent through the API must include a timezone. The suffix `Z` means UTC.

The web interface converts the date selected in the browser to an ISO timestamp before sending it to the API.

### Check click statistics

Replace `YOUR_SHORT_CODE` with the code returned when creating a link:

```bash
curl http://localhost:8081/api/links/YOUR_SHORT_CODE/analytics
```

Example response:

```json
{
  "shortCode": "abc12345",
  "totalClicks": 12,
  "lastClickedAt": "2026-12-01T19:55:37Z"
}
```

Statistics are updated asynchronously. A new click may appear after the outbox relay publishes the event and analytics-service processes it.

## Reliable Event Delivery

The shortener does not publish click events directly from the redirect method.

Instead:

1. The redirect operation writes an event to `outbox_events` in a database transaction.
2. The event starts with status `PENDING`.
3. A scheduled relay reads up to 100 pending events, oldest first.
4. The relay publishes each event to Kafka and waits for acknowledgement.
5. After successful publication, it marks the event as `SENT`.
6. If publication fails, the event remains `PENDING` for another attempt.

The relay uses a five-second fixed delay between completed processing runs.

```text
Redirect request
      |
      v
PostgreSQL: PENDING outbox event
      |
      v
Outbox Relay
      |
      v
Kafka acknowledgement
      |
      v
PostgreSQL: SENT
```

Committed pending events survive application restarts as long as the database data is preserved.

### Duplicate delivery

The relay can fail after Kafka accepts an event but before the database records its `SENT` status. The event may then be published again.

Delivery is therefore at least once.

Each click has an `eventId`. Analytics-service uses it to avoid recording the same event twice.

### Processing failures

Events that still fail after the configured retries are published to:

```text
link-clicks-dead-letter
```

A separate consumer saves failed events to the analytics database. They can then be inspected through:

```text
GET /api/analytics/failed
```

## Request Correlation

The shortener reads the `X-Correlation-Id` request header.

If the header is missing or invalid, the application generates a UUID.

The ID is:

1. Added to the logging context through MDC.
2. Included in the click event.
3. Restored in MDC by the analytics consumer.
4. Removed from MDC when processing finishes.

Example:

```text
shortener-service [correlationId=request-123] Redirect for shortcode=abc12345
analytics-service [correlationId=request-123] Click received: shortCode=abc12345
```

`correlationId` identifies related processing for tracing.

`eventId` identifies an individual click event for duplicate detection.

Startup logs and background activity without a request context may show `correlationId=no-id`.

### Check correlation in PowerShell

```powershell
curl.exe -o NUL -H "X-Correlation-Id: demo-request" http://localhost:8081/YOUR_SHORT_CODE
```

Then, from the project root:

```powershell
docker compose logs app analytics-service | Select-String "demo-request"
```

## Monitoring

Both services expose metrics at:

```text
/actuator/prometheus
```

Prometheus periodically collects these metrics using the configuration in `prometheus/prometheus.yml`.

### Main metrics

| Metric | Description |
|---|---|
| `links_creation_total` | Successfully created links |
| `links_clicks_total` | Successful redirects |
| `outbox_pending_count` | Events waiting for publication |
| `http_server_requests_seconds_*` | HTTP request counts and durations |

Counters belong to a running application instance and may reset after a restart. They are operational metrics; persisted click statistics are stored in the analytics database.

### Grafana setup

1. Open http://localhost:3000.
2. Sign in using the local credentials.
3. Add a Prometheus data source.
4. Set its URL to `http://prometheus:9090`.
5. Import `grafana/dashboards/url-shortener.json`.
6. If a panel cannot find its data source, select the Prometheus source you created.
7. Save the dashboard.

The dashboard is exported as JSON. It is not imported automatically on a fresh installation.

The panels display:

- Redirects per minute.
- Created links per minute.
- Average redirect response time.
- Pending outbox events.

Useful PromQL queries:

```promql
sum(rate(links_clicks_total{application="shortener-service"}[5m])) * 60
```

```promql
sum(rate(links_creation_total{application="shortener-service"}[5m])) * 60
```

For the pending outbox gauge:

```promql
max(outbox_pending_count{application="shortener-service"})
```

A growing pending count means publication is falling behind. Check Kafka availability and relay logs.

## Run on Kubernetes with minikube

### Requirements

- Docker Desktop running with Linux containers
- minikube
- kubectl

Run the following commands from the project root.

### 1. Start the cluster

```bash
minikube start --driver=docker --cpus=4 --memory=6144
```

Check cluster status:

```bash
minikube status
kubectl get nodes
```

Start and stop the cluster through minikube commands.

### 2. Build application images inside minikube

```bash
minikube image build -t shortener-service:lvl7 ./shortener-service
minikube image build -t analytics-service:lvl7 ./analytics-service
```

The manifests use `imagePullPolicy: Never`, so both images must exist inside minikube.

### 3. Create the namespace

```bash
kubectl apply -f k8s/namespace.yaml
```

### 4. Create the database Secret

For a fresh installation, run this command once and replace the password:

```bash
kubectl create secret generic database-credentials --namespace=url-shortener --from-literal=DB_USERNAME=postgres --from-literal=DB_PASSWORD=replace-with-your-local-password
```

The PostgreSQL deployments and application deployments read credentials from this Secret.

The local `k8s/config/secret.yaml` file is excluded from Git. If you maintain that file yourself, apply it instead of creating the same Secret through the command above.

### 5. Apply the manifests

```bash
kubectl apply -R -f k8s/
kubectl wait --for=condition=Available deployment --all -n url-shortener --timeout=600s
```

Check resources:

```bash
kubectl get pods -n url-shortener
kubectl get svc -n url-shortener
kubectl get pvc -n url-shortener
```

Application pods should become ready, and persistent volume claims should have status `Bound`.

### 6. Open the application

```bash
kubectl port-forward -n url-shortener service/shortener-service 8081:8080
```

Keep this terminal open and visit:

```text
http://localhost:8081
```

Port forwarding connects a port on your computer to the service inside the cluster.

If Docker Compose is already using port 8081, stop its application container before starting port forwarding.

### Useful commands

View logs:

```bash
kubectl logs -n url-shortener deployment/shortener-service --tail=100
kubectl logs -n url-shortener deployment/analytics-service --tail=100
```

Inspect a failing pod:

```bash
kubectl describe pod YOUR_POD_NAME -n url-shortener
kubectl logs YOUR_POD_NAME -n url-shortener --previous
```

Scale the shortener:

```bash
kubectl scale deployment shortener-service --replicas=3 -n url-shortener
kubectl get pods -n url-shortener
kubectl scale deployment shortener-service --replicas=1 -n url-shortener
```

Rebuild after code changes:

```bash
minikube image build -t shortener-service:lvl7 ./shortener-service
kubectl rollout restart deployment/shortener-service -n url-shortener
```

Stop the cluster:

```bash
minikube stop
```

Prometheus and Grafana are included in Docker Compose only. The Kubernetes manifests deploy the application and its dependencies.

## Running Tests

JDK 21 is required. The repository includes Maven Wrapper scripts.

PowerShell, from the project root:

```powershell
Push-Location shortener-service
.\mvnw.cmd clean test
Pop-Location

Push-Location analytics-service
.\mvnw.cmd clean test
Pop-Location
```

Bash:

```bash
(cd shortener-service && sh mvnw clean test)
(cd analytics-service && sh mvnw clean test)
```

The tests cover link operations, redirects, rate limiting, analytics fallback, outbox publication, transaction rollback, event consumption and duplicate detection.

## Date Migration

Link timestamps use `Instant` in Java and `TIMESTAMP WITH TIME ZONE` in PostgreSQL.

The migration of older records assumes:

- Existing `created_at` values represent UTC.
- Existing `expires_at` values represent `Europe/Minsk` local time.

This assumption applies to legacy data created before timezone handling was corrected.

## Project Structure

```text
.
├── shortener-service/     # Links, redirects, cache, outbox and relay
├── analytics-service/     # Click processing, statistics and failed events
├── k8s/
│   ├── namespace.yaml
│   ├── config/            # ConfigMaps and local Secret
│   ├── infrastructure/    # PostgreSQL, Redis, Kafka and ZooKeeper
│   └── application/       # Application Deployments and Services
├── prometheus/            # Prometheus scrape configuration
├── grafana/
│   └── dashboards/        # Exported Grafana dashboard
├── docker-compose.yaml
└── README.md
```

## Scope

This is a learning project intended for local development and experimentation.

The supplied configuration is not a production deployment. It demonstrates the main patterns and their failure scenarios using a local infrastructure setup.