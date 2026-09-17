# Capsule Service Level Objectives (SLOs) & Service Level Indicators (SLIs)

This document establishes the Service Level Indicators (SLIs) and Service Level Objectives (SLOs) for the core microservices in the Capsule platform. 

The targets defined here follow standard Site Reliability Engineering (SRE) practices adapted for realistic capstone/staging engineering environments: targets are ambitious enough to protect end-user experience without requiring excessive operational overhead (e.g., targeting 99.0% - 99.5% availability rather than high-cost multi-region five-nines).

---

## Standard Measurement Framework

* **Measurement Window:** Rolling **30 days** (`30d`), evaluated continuously with localized 5-minute to 30-day aggregation windows.
* **Error Budget:** Calculated as `100% - SLO Target`. For example, a 99.5% availability target grants a 0.5% monthly error budget.
* **Visual Dashboards:** All indicators map directly to Grafana dashboards provisioned in `monitoring/grafana/dashboards/`.

---

## 1. Backend Service (`return-refund-backend`)

The backend coordinates return submissions, approvals, rejections, and payment refund processing.

| SLI Name | PromQL Expression | SLO Target | Window | Rationale | Dashboard & Panel |
|---|---|---|---|---|---|
| **API Availability** | `1 - (sum(rate(http_server_requests_seconds_count{job="backend",status=~"5.."}[30d])) / sum(rate(http_server_requests_seconds_count{job="backend"}[30d])))` | **≥ 99.5%** | Rolling 30d | Read and submission endpoints should rarely return 5xx errors to prevent disrupted customer return journeys. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `Errors – HTTP 5xx Error Rate` |
| **API Read/General Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{job="backend",uri!~".*refund.*"}[30d])))` | **< 300 ms** | Rolling 30d | Return queries and status lookups are user-facing interactive calls that must feel instantaneous. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Refund Execution Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(capsule_refund_processing_duration_seconds_bucket[30d])))` | **< 800 ms** | Rolling 30d | Refund processing touches external gateway/bank calls and database transactions, justifying a higher upper threshold while still avoiding HTTP client timeouts. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Refund Success Rate** | `sum(rate(capsule_refunds_processed_total{outcome="success"}[30d])) / sum(rate(capsule_refunds_processed_total[30d]))` | **≥ 98.0%** | Rolling 30d | Failed refunds lead to severe customer friction and financial reconciliation overhead. A 2% failure budget accounts for intermittent payment gateway errors. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `SLI – Refund Success Rate` |
| **JVM Memory Headroom** | `1 - (sum(jvm_memory_used_bytes{job="backend",area="heap"}) / sum(jvm_memory_max_bytes{job="backend",area="heap"}))` | **> 20.0%** (Heap < 80%) | Rolling 30d | Prevents frequent stop-the-world GC pauses and out-of-memory crash loops during traffic bursts. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `Saturation – JVM Heap Used %` |

---

## 2. Notification Service (`notification-service`)

The notification service delivers email and in-app alerts when refund or return milestones are reached.

| SLI Name | PromQL Expression | SLO Target | Window | Rationale | Dashboard & Panel |
|---|---|---|---|---|---|
| **Service Availability** | `1 - (sum(rate(http_server_requests_seconds_count{job="notification-service",status=~"5.."}[30d])) / sum(rate(http_server_requests_seconds_count{job="notification-service"}[30d])))` | **≥ 99.5%** | Rolling 30d | Upstream microservices rely on fire-and-forget or synchronous notification dispatches; 5xx responses signal internal failures. | [Capsule Notification Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-notification.json): `Errors – HTTP 5xx Error Rate` |
| **Notification Ingestion Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{job="notification-service"}[30d])))` | **< 250 ms** | Rolling 30d | Notification endpoints persist alerts to MongoDB or in-memory stores and should promptly acknowledge requests. | [Capsule Notification Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-notification.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Notification Delivery Rate** | `sum(rate(capsule_notifications_sent_total{status="sent"}[30d])) / sum(rate(capsule_notifications_sent_total[30d]))` | **≥ 97.0%** | Rolling 30d | External notification channels (SMTP, SMS providers) occasionally experience delivery issues. 97% delivery ensures reliability while accommodating provider retries. | [Capsule Notification Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-notification.json): `SLI – Notification Delivery Rate (by Channel)` |
| **Process CPU Utilization** | `process_cpu_usage{job="notification-service"}` | **< 75.0%** | Rolling 30d | Ensures the notification engine maintains sufficient CPU margin to process background queue dispatches without thread starvation. | [Capsule Notification Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-notification.json): `Saturation – CPU Usage` |

---

## 3. Audit Service (`audit-service`)

The audit service immutably records all compliance actions, inspection reports, and return state transitions.

| SLI Name | PromQL Expression | SLO Target | Window | Rationale | Dashboard & Panel |
|---|---|---|---|---|---|
| **Service Availability** | `1 - (sum(rate(http_server_requests_seconds_count{job="audit-service",status=~"5.."}[30d])) / sum(rate(http_server_requests_seconds_count{job="audit-service"}[30d])))` | **≥ 99.8%** | Rolling 30d | Audit logging is critical for regulatory compliance and tracing. Failures must be extremely rare. | [Capsule Audit Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-audit.json): `Errors – HTTP 5xx Error Rate` |
| **Audit Ingestion Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{job="audit-service"}[30d])))` | **< 200 ms** | Rolling 30d | Fast append-only writes to MongoDB/fallback store ensure calling services are not blocked during cross-cutting audit calls. | [Capsule Audit Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-audit.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Audit Log Ingestion Throughput Integrity** | `sum(rate(capsule_audit_events_written_total[30d]))` | **Consistent with platform event rate** | Rolling 30d | Verifies audit event capture does not drop to 0 during operational hours when returns and refunds are active. | [Capsule Audit Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-audit.json): `SLI – Audit Events Written per Second (by Type)` |
| **JVM Memory Headroom** | `1 - (sum(jvm_memory_used_bytes{job="audit-service",area="heap"}) / sum(jvm_memory_max_bytes{job="audit-service",area="heap"}))` | **> 20.0%** (Heap < 80%) | Rolling 30d | Protects against memory leaks in the write path and fallback in-memory audit store. | [Capsule Audit Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-audit.json): `Saturation – JVM Heap Used %` |

---

## 4. Feedback Service (`feedback-service`)

The feedback service handles customer ratings and feedback submissions following completed refunds.

| SLI Name | PromQL Expression | SLO Target | Window | Rationale | Dashboard & Panel |
|---|---|---|---|---|---|
| **Service Availability** | `1 - (sum(rate(http_server_requests_seconds_count{job="feedback-service",status=~"5.."}[30d])) / sum(rate(http_server_requests_seconds_count{job="feedback-service"}[30d])))` | **≥ 99.0%** | Rolling 30d | While important for CSAT tracking, feedback submission is non-transactional and non-blocking for payments. 99.0% is a balanced target. | [Capsule Feedback Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-feedback.json): `Errors – HTTP 5xx Error Rate` |
| **Feedback Submission Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{job="feedback-service"}[30d])))` | **< 350 ms** | Rolling 30d | Feedback submissions validate refund status via synchronous inter-service communication before persisting. 350ms ensures a smooth UI submission experience. | [Capsule Feedback Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-feedback.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Feedback Ingestion Health** | `sum(rate(capsule_feedback_submitted_total[30d]))` | **> 0 during customer return activity** | Rolling 30d | Confirms the feedback intake pipeline is healthy and active across positive (`4-5`), neutral (`3`), and negative (`1-2`) buckets. | [Capsule Feedback Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-feedback.json): `SLI – Feedback Submissions by Rating Bucket` |
| **Process CPU Utilization** | `process_cpu_usage{job="feedback-service"}` | **< 70.0%** | Rolling 30d | Prevents compute saturation during high-volume feedback export or analytics queries. | [Capsule Feedback Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-feedback.json): `Saturation – CPU Usage` |

---

## 5. Overview Cross-Reference

At the platform level, the [Capsule Service Overview](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-overview.json) dashboard aggregates cluster-wide health across all 4 services:

1. **HTTP Requests Per Second:** Visualizes traffic demand vs. platform capacity.
2. **HTTP 5xx Rate:** Tracks aggregate error budget burn rate.
3. **JVM Memory Used:** Monitors global memory trends to catch memory leaks early.
4. **Service Availability:** Tracks the binary uptime target (`count(up{job="capsule-services"} == 1) == 4`).
