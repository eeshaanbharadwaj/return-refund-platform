# Return and Refund Platform | Monitoring & Observability Demo 

## Project Context

Return & Refund Management Platform — a microservices-based system built to handle end-to-end product returns and refunds for an e-commerce-style business.

This demo covers the **Monitoring + Observability + SRE Tech Stack** work added on top of the platform: custom metrics, dashboards, defined reliability targets, error budgets, and alerting — so the platform's health can be measured and trusted, not just assumed.

## The Application

Capsule handles returns: request → inspection → refund decision → payment → notification → audit → customer feedback.

## System Architecture

```mermaid
flowchart LR
    FE[Frontend] --> BE[Backend]
    FE --> FS[Feedback Service]
    BE --> NS[Notification Service]
    BE --> AS[Audit Service]
    BE --> DB[(MongoDB)]
```

| Service | Job |
|---|---|
| Frontend | What the customer sees |
| Backend | Core return & refund logic |
| Notification Service | Sends emails/SMS |
| Audit Service | Records what happened, for compliance |
| Feedback Service | Collects post-refund feedback |
| MongoDB | Stores everything |

---

## Why Add Monitoring at All?

| Without it | With Prometheus + Grafana + SLOs + Alerts |
|---|---|
| We find out something's broken when a customer complains | We see it the moment it starts happening |
| "Is the app slow today?" — nobody actually knows | Dashboards show exact response times, live |
| No agreed definition of "working well enough" | SLOs give a clear, numeric target everyone agrees on |
| No way to say how much risk is left before a target is missed | Error budget gives an exact, spendable number |
| Problems are found by manually checking things | Alerts page the moment a rule is crossed — before it's a full outage |

This is the shift from **reactive firefighting** to **proactive, measurable reliability**.

---

## Monitoring Architecture

```mermaid
flowchart LR
    BE[Backend] --> P[Prometheus]
    NS[Notification] --> P
    AS[Audit] --> P
    FS[Feedback] --> P
    P --> G[Grafana]
    P --> A[Alerts]
```

**Why Prometheus + Grafana specifically:** every service already exposes live health/metric data (`/actuator/prometheus`) — Prometheus just needs to check it every 15 seconds and remember it. Grafana turns that raw memory into charts a human can read at a glance instead of reading logs line by line.

---

## Custom Metrics (Business SLIs)

Generic metrics tell you the server is alive. They don't tell you if the *business* is working. So we added metrics for the things that actually matter:

| Metric | Tracks |
|---|---|
| `capsule_return_requests_total` | How many returns are coming in, and their status |
| `capsule_refunds_processed_total` | How many refunds succeeded vs failed |
| `capsule_refund_processing_duration_seconds` | How long a refund actually takes |
| `capsule_notifications_sent_total` | Whether customers are actually getting notified |
| `capsule_audit_events_written_total` | Whether every action is being recorded |
| `capsule_feedback_submitted_total` | How much feedback is coming in |

**Why this matters:** "the server responded" and "the refund actually went through" are two different questions. Only the second one is what the business cares about.

---

## Grafana Dashboards (Golden Signals)

| Signal | Plain meaning | Shown as |
|---|---|---|
| Latency | How fast is it responding | p50 / p95 / p99 response time |
| Traffic | How much load is it under | Requests per second |
| Errors | How often is it failing | 5xx error rate |
| Saturation | How close to its limit | Memory / CPU usage |

These four together are the industry-standard way to answer "is this service actually healthy?" in one glance, instead of guessing.

---

## SLOs & SLIs — The Promise and the Measurement

- **SLI** = what we measure (e.g. "% of refunds that succeed")
- **SLO** = the promise we make about it (e.g. "98% of refunds succeed")

| Service | Our Promise (SLO) |
|---|---|
| Backend | 99.5% uptime · refunds respond in <300ms · 98% refund success |
| Notification Service | 99.5% uptime · notifications delivered <250ms · 97% delivery |
| Audit Service | 99.8% uptime · every action logged reliably |
| Feedback Service | 99.0% uptime · feedback captured reliably |

**Why this matters:** without an SLO, "good enough" is just a feeling. With one, it's a number everyone — engineering, product, leadership — agrees on.

---

## Error Budget — How Much Failure We're Allowed

```mermaid
flowchart LR
    T[Total budget: 216 min / 30 days] --> U[Used: ~4 min]
    T --> R[Remaining: ~212 min]
```

**Plain terms:** if the SLO is 99.5% uptime, we're *allowed* to be down for 216 minutes a month. That's the error budget. Spend it fast (a "fast burn") and we get paged immediately — spend it slowly and it's just a warning.

**Why this matters:** it turns "something's a little off" from a vague worry into an exact, trackable number — how much risk is left before we've broken our promise.

---

## Health Checks & Alerting Rules

| Alert | Fires when |
|---|---|
| `ServiceDown` | A service stops responding entirely |
| `HighErrorRate` | Too many failed requests |
| `HighLatency` | Responses are too slow |
| `ErrorBudgetFastBurn` | Burning the monthly budget in days, not weeks |
| `ErrorBudgetSlowBurn` | Slowly trending toward breaking the promise |
| `HighMemorySaturation` | Service is close to running out of memory |

**Why this matters:** health checks answer "is it alive?" Alerts answer "is it about to become a problem?" — the second one is what actually prevents outages instead of just detecting them after the fact.

---

## Docker Compose Stack

| Service | Role |
|---|---|
| `mongodb` | Data store |
| `frontend`, `backend`, `notification-service`, `audit-service`, `feedback-service` | The application |
| `prometheus` | Collects metrics, evaluates alert rules |
| `grafana` | Visualizes everything |

```bash
docker compose up --build -d
```

One command brings up the entire application **and** its full monitoring stack together — nothing is bolted on separately.

---

## Summary

- We didn't just add dashboards — we defined what "working" means (SLOs), how to measure it (SLIs), how much failure is tolerable (error budgets), and how to get warned before it's too late (alerts).
- This moves reliability from a gut feeling to a measured, agreed-upon, and actively monitored target.
