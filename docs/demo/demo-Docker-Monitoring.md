# CAP-19 Return & Refund Platform — Docker Monitoring Demo

**Capstone Demo** — how the observability layer is built on top of the containerized platform.

---

## 1. What this demo covers

This walkthrough shows the monitoring stack that sits alongside the five application services. You will:

1. Start the full stack with `docker compose up`
2. Open Grafana and explore the golden-signal dashboards
3. Inspect the error budget gauge panel
4. View Prometheus alerting rules
5. Break something on purpose and watch an alert fire live

---

## 2. What runs

Everything from the core platform, plus two observability containers:

| Component | Role | Host Port |
|---|---|---|
| Frontend (React → Nginx) | Role dashboards | 3002 |
| Backend | Returns, inspection, decision, analytics | 8090 |
| Notification | Simulated notifications | 8081 |
| Audit | Central audit log | 8082 |
| Feedback | Post-refund ratings | 8084 |
| MongoDB 7 | Four databases on one engine | 27017 |
| **Prometheus** | Metrics scraping, alerting rules | 9091 |
| **Grafana** | Dashboard visualization | 3001 |

> Ports 8090, 9091, and 3002 are remapped to avoid conflicts with other local services. Internal Docker networking is unchanged.

```mermaid
flowchart LR
  B[Browser] --> N[Nginx]
  N --> BE[Backend]
  BE --> NT[Notify]
  BE --> AU[Audit]
  FB[Feedback] --> BE
  BE --> M[(MongoDB)]
  NT --> M
  AU --> M
  FB --> M
  P[Prometheus] -.->|scrape /actuator/prometheus| BE
  P -.-> NT
  P -.-> AU
  P -.-> FB
  G[Grafana] -->|PromQL| P
```

---

## 3. Start the stack

```bash
docker compose up --build -d
docker compose ps          # all 8 containers should be healthy/running
```

Wait until all Java services report `(healthy)`. MongoDB starts first, then audit + notification, then backend, then feedback + frontend. Prometheus and Grafana start in parallel.

### Drive traffic for metrics

```bash
# Run the smoke test a few times to seed custom metrics
BACKEND_URL=http://localhost:8090 node scripts/smoke-test.js
BACKEND_URL=http://localhost:8090 node scripts/smoke-test.js
BACKEND_URL=http://localhost:8090 node scripts/smoke-test.js
```

Each run exercises the full lifecycle: `REQUESTED → RECEIVED → INSPECTED → REFUND_APPROVED → REFUNDED` plus a feedback submission.

---

## 4. Golden signals in Grafana

Open Grafana at **http://localhost:3001** (default credentials: `admin` / `admin`).

Navigate to **Dashboards → Capsule** folder. You will see five dashboards:

| Dashboard | What it shows |
|---|---|
| Capsule Service Overview | High-level health for all services |
| Capsule Backend Service | 4 golden signals + custom SLIs for the return-refund API |
| Capsule Audit Service | 4 golden signals + audit event rate |
| Capsule Notification Service | 4 golden signals + notification delivery rate |
| Capsule Feedback Service | 4 golden signals + feedback submission rate |

### Four golden signals per service

Each service dashboard contains panels for:

1. **Latency** — p50, p95, p99 of `http_server_requests_seconds` (histogram quantile)
2. **Traffic** — `rate(http_server_requests_seconds_count[5m])` by route
3. **Errors** — 5xx error ratio as a percentage
4. **Saturation** — JVM heap usage ratio and process CPU usage

### Demo checkpoint

Click into **Capsule Backend Service**. After running the smoke test, you should see:
- Latency percentile lines on the Latency panel
- Request rate spikes on the Traffic panel
- 0% on the Error Rate panel (no 5xx errors in the smoke test)
- JVM memory and CPU readings on the Saturation panels

---

## 5. Custom SLI panels

Each service dashboard also has a custom SLI panel from the business metrics instrumented in Phase 2:

| Service | Custom Panel | Metric |
|---|---|---|
| Backend | Refund Success Rate | `capsule_refunds_processed_total` by outcome |
| Backend | Return Requests by Status | `capsule_return_requests_total` by status |
| Backend | Refund Processing Duration | `capsule_refund_processing_duration_seconds` |
| Notification | Notification Delivery Rate | `capsule_notifications_sent_total` by channel/status |
| Audit | Audit Event Rate | `capsule_audit_events_written_total` by event_type |
| Feedback | Feedback Submission Rate | `capsule_feedback_submitted_total` by rating_bucket |

---

## 6. Error budget panel

On the **Capsule Backend Service** dashboard, scroll to the **Error Budget Remaining** gauge panel.

This panel shows the current 30-day error budget consumption as a percentage:
- **Formula**: `burn_rate = (1 − success_ratio) / error_budget`
- **SLO**: 99.5% availability → 0.5% error budget → 216 minutes of downtime per 30 days
- **Gauge ranges**: 0–100% remaining budget (green → yellow → red)

After the smoke test with all successful requests, you should see the budget at approximately **100% remaining**.

See [docs/observability/SLO-SLI.md](../observability/SLO-SLI.md) for the full SLO/SLI definitions, error budget formula, and burn rate worked examples.

---

## 7. Prometheus alerting rules

Open Prometheus at **http://localhost:9091/alerts**.

You will see 4 groups with 7 rules each (28 total), all in `inactive` state:

| Rule | Severity | Fires when |
|---|---|---|
| ServiceDown | critical | `up == 0` for 1 minute |
| HighErrorRate (warning) | warning | 5xx ratio > 5% over 5 minutes |
| HighErrorRate (critical) | critical | 5xx ratio > 15% over 5 minutes |
| HighLatency | warning | p95 latency exceeds SLO for 5 minutes |
| ErrorBudgetFastBurn | critical | burn rate > 14× for 5 minutes |
| ErrorBudgetSlowBurn | warning | burn rate > 3× for 1 hour |
| HighMemorySaturation | warning | JVM heap > 85% for 10 minutes |

### Demo checkpoint

Confirm all rules show **inactive** (green). No syntax errors visible. Click any rule to expand and see the PromQL expression.

---

## 8. "Break something on purpose" — live alert demo

Stop one service to trigger the `ServiceDown` alert:

```bash
docker compose stop audit-service
```

Wait ~1 minute, then refresh **http://localhost:9091/alerts**.

The `ServiceDown` rule in the **audit-service-alerts** group should transition:

```
inactive  →  pending  →  firing (after for: 1m)
```

You can also observe:
- The Grafana **Capsule Audit Service** dashboard will show gaps in all panels (no more scrape data)
- The **Capsule Service Overview** will show one target down

### Restore and confirm recovery

```bash
docker compose start audit-service
```

Wait for the service to become healthy again (~20–30 seconds), then after one more minute the alert will return to `inactive`.

### Optional: trigger HighErrorRate

To trigger the HighErrorRate alert, you can send requests to an invalid endpoint repeatedly:

```bash
for i in $(seq 1 100); do
  curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8090/api/nonexistent
done
```

This generates a burst of 404s (which are not 5xx, so won't fire the alert). For a true 5xx burst, you could stop MongoDB while the backend is running — the backend will start returning 500s on data-dependent endpoints, which will push the error ratio above the 5% threshold.

---

## 9. Cleanup

```bash
docker compose down           # stop and remove containers
docker compose down -v        # also remove persistent volumes (MongoDB data, Grafana state)
```

---

## 10. Architecture summary

```mermaid
flowchart TB
    subgraph APP["Application Layer"]
        FE["Frontend :3002"]
        BE["Backend :8090"]
        NT["Notification :8081"]
        AU["Audit :8082"]
        FB["Feedback :8084"]
        DB[("MongoDB :27017")]
    end

    subgraph OBS["Observability Layer"]
        PR["Prometheus :9091"]
        GR["Grafana :3001"]
    end

    FE --> BE
    BE --> NT
    BE --> AU
    FB --> BE
    BE --> DB
    NT --> DB
    AU --> DB
    FB --> DB

    PR -.->|"scrape every 15s"| BE
    PR -.-> NT
    PR -.-> AU
    PR -.-> FB
    GR -->|PromQL| PR

    style APP fill:#E8F1FF,stroke:#2563EB,color:#172554,stroke-width:2px
    style OBS fill:#ECFDF5,stroke:#059669,color:#064E3B,stroke-width:2px
```

### Key takeaway

The monitoring stack is fully provisioned: dashboards, datasources, and alerting rules are all loaded from version-controlled configuration files. Starting the stack with `docker compose up` gives you production-grade observability out of the box — no manual Grafana/Prometheus configuration needed.
