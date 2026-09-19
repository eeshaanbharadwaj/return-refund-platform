# Capsule Return & Refund Platform

## The Application

Return requests move through inspection, approval, refund, notification, audit, and customer feedback workflows.

## System Architecture

```mermaid
flowchart LR
    FE[Frontend<br/>:3002] --> API[Backend<br/>:8080]
    API --> NOTIFY[notification-service<br/>:8081]
    API --> AUDIT[audit-service<br/>:8082]
    API --> DB[(MongoDB<br/>:27017)]
    NOTIFY --> DB
    AUDIT --> DB
    FE --> FB[feedback-service\n:8084]
    FB --> API
    FB --> DB
```

- Return/refund orchestration - `backend`
- Customer messages — `notification-service`
- Compliance trail — `audit-service`
- Ratings and comments — `feedback-service`

## Monitoring Architecture

```mermaid
flowchart LR
    B[backend<br/>/actuator/prometheus]
    N[notification-service<br/>/actuator/prometheus]
    A[audit-service<br/>/actuator/prometheus]
    F[feedback-service<br/>/actuator/prometheus]
    P[Prometheus<br/>:9090]
    G[Grafana<br/>:3000]
    X[Prometheus Alerts]
    B --> P
    N --> P
    A --> P
    F --> P
    P --> G
    P --> X
```

- Docker network: `capsule-net`
- Scrape job: `capsule-services`
- Service identity: `service` label
- Dashboard window: rolling `now-1h`

## Prometheus Metrics (Custom SLIs)

| Metric Name | What It Tracks | Why It Matters |
|---|---|---|
| `capsule_return_requests_total` | Return requests by status | Lifecycle demand and outcomes |
| `capsule_refunds_processed_total` | Refunds by outcome | Payment success/failure |
| `capsule_refund_processing_duration_seconds` | Refund processing duration | Refund latency SLI |
| `capsule_notifications_sent_total` | Notifications by channel/status | Delivery reliability |
| `capsule_audit_events_written_total` | Audit events by type | Compliance write continuity |
| `capsule_feedback_submitted_total` | Feedback by rating bucket | Customer signal activity |

## Grafana Dashboards (Golden Signals)

| Signal | What It Means | Where It Is Shown |
|---|---|---|
| Availability | Service is reachable | `Service Availability` on every service dashboard; `Service Availability` on `Capsule Service Overview` |
| Latency | p50/p95/p99 request duration | `Latency - p50 / p95 / p99 (ms)`; overview `Golden Signal - Latency p95 (ms)` |
| Traffic | Request throughput | `Traffic - Request Rate (req/s)`; overview `Golden Signal - Traffic (req/s)` |
| Errors | HTTP 5xx proportion | `Errors - HTTP 5xx Rate (%)`; overview `Golden Signal - Errors (%)` |
| Saturation | JVM heap and CPU pressure | `Saturation - JVM Heap and CPU (%)`; overview `Golden Signal - JVM Heap (%)` |

## SLOs & SLIs

SLO = the reliability promise. SLI = the measurement. Error budget = the allowed miss against that promise.

| Service | Promise (SLO) | Measured By (SLI, plain terms) |
|---|---|---|
| `backend` | Availability >= 99.5%; API p95 < 300 ms; refund p95 < 800 ms; refund success >= 98%; heap headroom > 20% | 5xx-free request ratio; HTTP/refund histogram p95; successful refunds / all refunds; JVM heap headroom |
| `notification-service` | Availability >= 99.5%; ingestion p95 < 250 ms; delivery >= 97%; CPU < 75% | 5xx-free request ratio; HTTP histogram p95; sent / attempted notifications; process CPU |
| `audit-service` | Availability >= 99.8%; ingestion p95 < 200 ms; event writes consistent; heap headroom > 20% | 5xx-free request ratio; HTTP histogram p95; audit-event counter rate; JVM heap headroom |
| `feedback-service` | Availability >= 99.0%; submission p95 < 350 ms; submissions > 0 during activity; CPU < 70% | 5xx-free request ratio; HTTP histogram p95; feedback counter rate; process CPU |

## Error Budget

```text
Backend availability SLO (30 days): 99.5%
Allowed miss: 0.5% = 216 minutes (3 h 36 m)

Used in current demo:      [....................] 0%
Remaining:                 [####################] 100%
```

- Fast burn: `14x` = `7%` errors; budget depleted in about `2.14 days`
- Slow burn: `2x` = `1%` errors; budget depleted in `15 days`
- Current `Error Budget Remaining`: `1` (no observed 5xx burn)

## Health Checks & Alerts

| Alert Name | What It Catches |
|---|---|
| `ServiceDown` | Prometheus target unavailable for 1 minute |
| `HighErrorRate` | HTTP 5xx rate above 5% or 15% thresholds |
| `HighLatency` | Service p95 above its SLO threshold |
| `ErrorBudgetFastBurn` | 14x error-budget burn over 5 minutes |
| `ErrorBudgetSlowBurn` | 3x error-budget burn over 1 hour |
| `HighMemorySaturation` | JVM heap above 85% for 10 minutes |

## Docker Compose Stack

The repository defines **8 Compose services** (not 6):

| Service | Role |
|---|---|
| `mongodb` | Persistent document store |
| `notification-service` | Notification API |
| `audit-service` | Audit log API |
| `feedback-service` | Customer feedback API |
| `backend` | Return/refund API |
| `frontend` | Web UI |
| `prometheus` | Metrics scraping and alert rules |
| `grafana` | Dashboards |

```bash
docker compose up --build -d
```

## Summary

- Four services, one monitored request path
- Golden signals plus business SLIs
- SLOs, error budgets, and actionable alerts
