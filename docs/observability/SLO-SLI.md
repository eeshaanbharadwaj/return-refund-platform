# Capsule Service Level Objectives (SLOs) & Service Level Indicators (SLIs)

This document establishes the Service Level Indicators (SLIs) and Service Level Objectives (SLOs) for the core microservices in the Capsule platform. 

The targets defined here follow standard Site Reliability Engineering (SRE) practices adapted for realistic capstone/staging engineering environments: targets are ambitious enough to protect end-user experience without requiring excessive operational overhead (e.g., targeting 99.0% - 99.5% availability rather than high-cost multi-region five-nines).

---

## Standard Measurement Framework

* **Measurement Window:** Rolling **30 days** (`30d`), evaluated continuously with localized 5-minute to 30-day aggregation windows.
* **Error Budget:** Calculated as `100% - SLO Target`. For example, a 99.5% availability target grants a 0.5% monthly error budget.
* **Visual Dashboards:** All indicators map directly to Grafana dashboards provisioned in `monitoring/grafana/dashboards/`.

### Health Triad: Liveness vs. Readiness vs. SLO-Based Health

A robust reliability architecture differentiates three distinct tiers of system health:
1. **Liveness (`/actuator/health/liveness`):** Answers *"Is the application process alive?"* If liveness fails (e.g., deadlocked thread pool, internal unrecoverable state), the container runtime or orchestrator intervenes to restart the container.
2. **Readiness (`/actuator/health/readiness`):** Answers *"Can the service currently accept and serve incoming traffic?"* A service may be running but temporarily unready (e.g., during boot warmup, database reconnection, or transient dependency recovery). Failing readiness temporarily detaches the instance from load-balancer routing without killing the process.
3. **SLO-Based Health (SLIs & Error Budget Burn):** Answers *"Is the service fulfilling its user-facing performance and reliability promises over time?"* A microservice can be both live and ready (passing binary health probes) while still failing user expectations due to elevated latency, intermittent 5xx spikes, or slow payment processing. SLO-based health evaluates continuous metrics against service level objectives over statistical windows to detect subtle degradation and trigger engineering action before catastrophic outages occur.

---

## 1. Backend Service (`return-refund-backend`)

The backend coordinates return submissions, approvals, rejections, and payment refund processing.

| SLI Name | PromQL Expression | SLO Target | Window | Rationale | Dashboard & Panel |
|---|---|---|---|---|---|
| **API Availability** | `1 - ((sum(rate(http_server_requests_seconds_count{service="backend",status=~"5.."}[30d])) or vector(0)) / sum(rate(http_server_requests_seconds_count{service="backend"}[30d])))` | **≥ 99.5%** | Rolling 30d | Read and submission endpoints should rarely return 5xx errors to prevent disrupted customer return journeys. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `Errors – HTTP 5xx Error Rate` |
| **API Read/General Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{service="backend",uri!~".*refund.*"}[30d])))` | **< 300 ms** | Rolling 30d | Return queries and status lookups are user-facing interactive calls that must feel instantaneous. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Refund Execution Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(capsule_refund_processing_duration_seconds_bucket[30d])))` | **< 800 ms** | Rolling 30d | Refund processing touches external gateway/bank calls and database transactions, justifying a higher upper threshold while still avoiding HTTP client timeouts. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Refund Success Rate** | `sum(rate(capsule_refunds_processed_total{outcome="success"}[30d])) / sum(rate(capsule_refunds_processed_total[30d]))` | **≥ 98.0%** | Rolling 30d | Failed refunds lead to severe customer friction and financial reconciliation overhead. A 2% failure budget accounts for intermittent payment gateway errors. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `SLI – Refund Success Rate` |
| **JVM Memory Headroom** | `1 - (sum(jvm_memory_used_bytes{service="backend",area="heap"}) / sum(jvm_memory_max_bytes{service="backend",area="heap"}))` | **> 20.0%** (Heap < 80%) | Rolling 30d | Prevents frequent stop-the-world GC pauses and out-of-memory crash loops during traffic bursts. | [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json): `Saturation – JVM Heap Used %` |

---

## 2. Notification Service (`notification-service`)

The notification service delivers email and in-app alerts when refund or return milestones are reached.

| SLI Name | PromQL Expression | SLO Target | Window | Rationale | Dashboard & Panel |
|---|---|---|---|---|---|
| **Service Availability** | `1 - ((sum(rate(http_server_requests_seconds_count{service="notification-service",status=~"5.."}[30d])) or vector(0)) / sum(rate(http_server_requests_seconds_count{service="notification-service"}[30d])))` | **≥ 99.5%** | Rolling 30d | Upstream microservices rely on fire-and-forget or synchronous notification dispatches; 5xx responses signal internal failures. | [Capsule Notification Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-notification.json): `Errors – HTTP 5xx Error Rate` |
| **Notification Ingestion Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{service="notification-service"}[30d])))` | **< 250 ms** | Rolling 30d | Notification endpoints persist alerts to MongoDB or in-memory stores and should promptly acknowledge requests. | [Capsule Notification Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-notification.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Notification Delivery Rate** | `sum(rate(capsule_notifications_sent_total{status="sent"}[30d])) / sum(rate(capsule_notifications_sent_total[30d]))` | **≥ 97.0%** | Rolling 30d | External notification channels (SMTP, SMS providers) occasionally experience delivery issues. 97% delivery ensures reliability while accommodating provider retries. | [Capsule Notification Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-notification.json): `SLI – Notification Delivery Rate (by Channel)` |
| **Process CPU Utilization** | `process_cpu_usage{service="notification-service"}` | **< 75.0%** | Rolling 30d | Ensures the notification engine maintains sufficient CPU margin to process background queue dispatches without thread starvation. | [Capsule Notification Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-notification.json): `Saturation – CPU Usage` |

---

## 3. Audit Service (`audit-service`)

The audit service immutably records all compliance actions, inspection reports, and return state transitions.

| SLI Name | PromQL Expression | SLO Target | Window | Rationale | Dashboard & Panel |
|---|---|---|---|---|---|
| **Service Availability** | `1 - ((sum(rate(http_server_requests_seconds_count{service="audit-service",status=~"5.."}[30d])) or vector(0)) / sum(rate(http_server_requests_seconds_count{service="audit-service"}[30d])))` | **≥ 99.8%** | Rolling 30d | Audit logging is critical for regulatory compliance and tracing. Failures must be extremely rare. | [Capsule Audit Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-audit.json): `Errors – HTTP 5xx Error Rate` |
| **Audit Ingestion Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{service="audit-service"}[30d])))` | **< 200 ms** | Rolling 30d | Fast append-only writes to MongoDB/fallback store ensure calling services are not blocked during cross-cutting audit calls. | [Capsule Audit Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-audit.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Audit Log Ingestion Throughput Integrity** | `sum(rate(capsule_audit_events_written_total[30d]))` | **Consistent with platform event rate** | Rolling 30d | Verifies audit event capture does not drop to 0 during operational hours when returns and refunds are active. | [Capsule Audit Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-audit.json): `SLI – Audit Events Written per Second (by Type)` |
| **JVM Memory Headroom** | `1 - (sum(jvm_memory_used_bytes{service="audit-service",area="heap"}) / sum(jvm_memory_max_bytes{service="audit-service",area="heap"}))` | **> 20.0%** (Heap < 80%) | Rolling 30d | Protects against memory leaks in the write path and fallback in-memory audit store. | [Capsule Audit Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-audit.json): `Saturation – JVM Heap Used %` |

---

## 4. Feedback Service (`feedback-service`)

The feedback service handles customer ratings and feedback submissions following completed refunds.

| SLI Name | PromQL Expression | SLO Target | Window | Rationale | Dashboard & Panel |
|---|---|---|---|---|---|
| **Service Availability** | `1 - ((sum(rate(http_server_requests_seconds_count{service="feedback-service",status=~"5.."}[30d])) or vector(0)) / sum(rate(http_server_requests_seconds_count{service="feedback-service"}[30d])))` | **≥ 99.0%** | Rolling 30d | While important for CSAT tracking, feedback submission is non-transactional and non-blocking for payments. 99.0% is a balanced target. | [Capsule Feedback Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-feedback.json): `Errors – HTTP 5xx Error Rate` |
| **Feedback Submission Latency (p95)** | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{service="feedback-service"}[30d])))` | **< 350 ms** | Rolling 30d | Feedback submissions validate refund status via synchronous inter-service communication before persisting. 350ms ensures a smooth UI submission experience. | [Capsule Feedback Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-feedback.json): `Latency – p50 / p95 / p99 (HTTP)` |
| **Feedback Ingestion Health** | `sum(rate(capsule_feedback_submitted_total[30d]))` | **> 0 during customer return activity** | Rolling 30d | Confirms the feedback intake pipeline is healthy and active across positive (`4-5`), neutral (`3`), and negative (`1-2`) buckets. | [Capsule Feedback Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-feedback.json): `SLI – Feedback Submissions by Rating Bucket` |
| **Process CPU Utilization** | `process_cpu_usage{service="feedback-service"}` | **< 70.0%** | Rolling 30d | Prevents compute saturation during high-volume feedback export or analytics queries. | [Capsule Feedback Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-feedback.json): `Saturation – CPU Usage` |

---

## 5. Error Budget & Burn Rate Alerting

An **Error Budget** quantifies the allowable unreliability of a service over a given measurement window (30 days). It balances reliability with engineering velocity by providing a clear threshold for when reliability issues must preempt feature work.

### 5.1 Error Budget Formula

$$\text{Error Budget} = 1 - \text{SLO Target}$$

For a **99.5%** Availability SLO over a 30-day rolling window:
$$\text{Error Budget} = 1 - 0.995 = 0.005 \quad (0.5\% \text{ of all requests or time})$$

### 5.2 Burn Rate PromQL per Service

The **burn rate** measures how fast the service is consuming its error budget relative to the acceptable rate over a 1-hour window. A burn rate of $1.0\times$ means the error budget will be exactly exhausted at the end of the 30-day window.

The generalized PromQL expression for 1-hour burn rate is:
```promql
burn_rate = (1 - (sum(rate(http_server_requests_seconds_count{status!~"5..",service="<svc>"}[1h])) / sum(rate(http_server_requests_seconds_count{service="<svc>"}[1h])))) / error_budget
```

Expressions tailored for each Capsule microservice:

* **Backend Service (`backend`, SLO = 99.5%, Budget = 0.005):**
  ```promql
  (1 - (sum(rate(http_server_requests_seconds_count{status!~"5..",service="backend"}[1h])) / sum(rate(http_server_requests_seconds_count{service="backend"}[1h])))) / 0.005
  ```
* **Notification Service (`notification-service`, SLO = 99.5%, Budget = 0.005):**
  ```promql
  (1 - (sum(rate(http_server_requests_seconds_count{status!~"5..",service="notification-service"}[1h])) / sum(rate(http_server_requests_seconds_count{service="notification-service"}[1h])))) / 0.005
  ```
* **Audit Service (`audit-service`, SLO = 99.8%, Budget = 0.002):**
  ```promql
  (1 - (sum(rate(http_server_requests_seconds_count{status!~"5..",service="audit-service"}[1h])) / sum(rate(http_server_requests_seconds_count{service="audit-service"}[1h])))) / 0.002
  ```
* **Feedback Service (`feedback-service`, SLO = 99.0%, Budget = 0.010):**
  ```promql
  (1 - (sum(rate(http_server_requests_seconds_count{status!~"5..",service="feedback-service"}[1h])) / sum(rate(http_server_requests_seconds_count{service="feedback-service"}[1h])))) / 0.010
  ```

---

### 5.3 Worked Numeric Example: Backend Service

#### 1. Total Downtime Budget (30-day Window)
* **Total window minutes:** $30 \text{ days} \times 24 \text{ hours/day} \times 60 \text{ minutes/hour} = 43{,}200 \text{ minutes}$
* **Availability SLO:** $99.5\%$ ($\text{Error Budget} = 0.5\% = 0.005$)
* **Allowable Downtime:** 
  $$43{,}200 \text{ minutes} \times 0.005 = 216 \text{ minutes} \quad (\mathbf{3 \text{ hours and } 36 \text{ minutes}})$$

#### 2. Practical Alerting Terms: Fast Burn vs. Slow Burn

| Burn Rate | Error Rate (% of Requests) | Time to 100% Budget Depletion | Budget Consumed in Window | Alerting Severity & Response Action |
|---|---|---|---|---|
| **$14\times$ (Fast Burn)** | $14 \times 0.5\% = \mathbf{7.0\%}$ | $\frac{30 \text{ days}}{14} \approx \mathbf{2.14 \text{ days}}$ (~51.4 hours) | **~2% of monthly budget in 1 hour** (~4.2 min downtime equivalent) | **Critical Pager (P1/P2):** Immediate on-call wake-up alert. Indicates an active, severe outage (e.g. database down, cascade failure) that will drain the monthly budget in ~2 days if unresolved. |
| **$6\times$ (Medium Burn)** | $6 \times 0.5\% = \mathbf{3.0\%}$ | $\frac{30 \text{ days}}{6} = \mathbf{5.0 \text{ days}}$ (120 hours) | **5% of monthly budget in 6 hours** (~10.8 min downtime equivalent) | **High Priority (P2/P3):** Urgent alert during working hours or escalation after 2 hours. Indicates substantial service degradation requiring same-day remediation. |
| **$2\times$ (Slow Burn)** | $2 \times 0.5\% = \mathbf{1.0\%}$ | $\frac{30 \text{ days}}{2} = \mathbf{15.0 \text{ days}}$ (360 hours) | **10% of monthly budget in 36 hours** (~21.6 min downtime equivalent) | **Low Priority / Ticket (P4):** Non-paging ticket filed into the engineering backlog. Indicates an intermittent leak, transient external timeouts, or edge-case bug for next-sprint triage. |

#### 3. Dashboard Visualization
The current 30-day budget consumption is visualized directly on the [Capsule Backend Service](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-backend.json) dashboard via the **`Error Budget Remaining`** gauge panel (`id: 12`).

---

## 6. Overview Cross-Reference

At the platform level, the [Capsule Service Overview](file:///c:/Users/eesbhara/OneDrive%20-%20Publicis%20Groupe/Desktop/Training/project/capsule-project/eeshaan-bharadwaj/monitoring/grafana/dashboards/capsule-overview.json) dashboard aggregates cluster-wide health across all 4 services:

1. **HTTP Requests Per Second:** Visualizes traffic demand vs. platform capacity.
2. **HTTP 5xx Rate:** Tracks aggregate error budget burn rate.
3. **JVM Memory Used:** Monitors global memory trends to catch memory leaks early.
4. **Service Availability:** Tracks the binary uptime target (`count(up{job="capsule-services"} == 1) == 4`).
