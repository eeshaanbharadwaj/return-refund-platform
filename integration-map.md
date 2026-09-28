# SRE Observability & ITIL ITSM Integration Map
**CAP-19 Return/Refund Platform · Version 1.0 · Owner: Platform Engineering & SRE**

---

## 1. Executive Summary & Purpose

This document establishes the bidirectional operational integration between **Site Reliability Engineering (SRE) Observability** (established in Capsule-8) and **IT Service Management (ITSM) / ITIL 4 Processes** (established in Capsule-9) for the CAP-19 return/refund platform.

Modern digital operations fail when SRE metrics (SLIs, SLOs, Prometheus alerts) and ITIL service management (SLAs, Incidents, Problems, Changes in ServiceNow) operate in silos. This integration map formalizes:

1. **SLO-to-SLA Governance:** How technical Service Level Objectives (SLOs) and Error Budgets act as internal leading indicators to protect customer-facing Service Level Agreements (SLAs).
2. **Automated Event-to-Incident Ingestion:** How alerts defined in `monitoring/prometheus/alerts.yml` programmatically trigger ServiceNow incident records with deterministic P1–P4 priorities, SLA schedules, and escalation paths.
3. **Observability-Driven Problem Management:** How recurring alert patterns, chronic error budget burn, and metric trends trigger proactive Root Cause Analyses (5 Whys), Known Error Database (KEDB) entries, and controlled Requests for Change (RFCs).

```mermaid
flowchart TD
    subgraph Observability["Capsule-8: SRE Observability Layer"]
        M[Microservice Metrics: backend, fraud-risk, etc.] --> P[Prometheus Scrape & Evaluation]
        P --> G[Grafana Dashboards & SLI Gauges]
        P --> A[Prometheus Alerts: alerts.yml]
    end

    subgraph IncidentMgmt["Capsule-9: ITIL Incident Management"]
        A -->|Webhook / API Payload| SN_INC[ServiceNow Incident Ingestion]
        SN_INC --> P1P4{P1–P4 Priority Evaluation}
        P1P4 -->|P1: 1h 24x7| L1[L1 On-Call Ops: Immediate Page]
        P1P4 -->|P2: 4h 24x7| L2[L2 Dev Lead: Supporting Outage]
        P1P4 -->|P3/P4: Business Hours| L1_Q[L1 Service Desk Queue]
    end

    subgraph ProblemMgmt["Capsule-9: ITIL Problem & Change Management"]
        SN_INC -->|3+ Recurring Incidents / Chronic Burn| PRB[Problem Record: 5 Whys RCA]
        PRB --> KEDB[KEDB Workaround Documentation]
        PRB --> RFC[Normal / Standard RFC]
        RFC --> CAB[CAB Review & Approval]
        RFC --> CD[CI/CD Deployment: Jenkins / Ansible]
        CD -->|Restores Health & Budget| M
    end

    classDef obs fill:#E0F2FE,stroke:#0284C7,color:#0C4A6E,stroke-width:2px;
    classDef inc fill:#FEF3C7,stroke:#D97706,color:#78350F,stroke-width:2px;
    classDef prb fill:#ECFDF5,stroke:#059669,color:#064E3B,stroke-width:2px;

    class M,P,G,A obs;
    class SN_INC,P1P4,L1,L2,L1_Q inc;
    class PRB,KEDB,RFC,CAB,CD prb;
```

---

## 2. Conceptual Boundary: SLI vs. SLO vs. SLA vs. Error Budget

To prevent organizational confusion, the CAP-19 platform strictly delineates the four reliability constructs:

| Construct | Definition | Audience | Time Horizon | Consequence of Breach |
|---|---|---|---|---|
| **SLI (Service Level Indicator)** | Quantitative measure of service behavior (e.g., error rate PromQL, p95 latency bucket). | Engineering / SRE | Real-time (1m–5m scrape) | Trigger metric anomaly detection. |
| **SLO (Service Level Objective)** | Target reliability goal agreed upon by engineering (e.g., 99.5% success over 30 days). | Product & SRE | Rolling 30 days | Freezes feature deployments; triggers reliability backlog sprints. |
| **SLA (Service Level Agreement)** | Formal business commitment made to service consumers (warehouse ops, finance, customers). | Operations, Business, ITIL | Calendar Month / Scheduled hours | Contractual penalty, executive escalation, ServiceNow SLA breach notification. |
| **Error Budget** | The allowable unreliability ($1 - \text{SLO}$). Margin for releases and operational risk. | Engineering Lead / Product Owner | Rolling 30-day budget window | Fast burn pages on-call; budget exhaustion halts normal changes. |

### The Safety Buffer Principle (SLO $\le$ SLA)
Internal engineering SLO targets are **strictly more stringent** than external ITIL SLA commitments. The difference constitutes the **operational safety buffer**:

$$\text{Safety Buffer} = \text{SLA Failure Allowance} - \text{SLO Error Budget}$$

For the core `return-refund-backend`:
* **Internal SLO:** $\ge 99.5\%$ availability ($0.5\%$ error budget $\approx 216\text{ minutes}$ allowable downtime per 30 days).
* **ServiceNow SLA MTTR (P1):** Must be acknowledged in $5\text{ minutes}$ and resolved within $1\text{ hour}$ ($60\text{ minutes}$).
* **Buffer Protection:** An incident burning through error budget at $14\times$ will trigger an immediate P1 alert within $5\text{ minutes}$. Because the SLA allows $60\text{ minutes}$ for resolution, the on-call engineer resolves the incident well before the 30-day error budget is exhausted ($2.14\text{ days}$ until total depletion), guaranteeing that the platform never breaches its customer-facing SLA commitment.

---

## 3. Microservice Mapping: SRE SLOs to ITIL SLAs

This table connects the microservice SLIs/SLOs defined in [`docs/observability/SLO-SLI.md`](docs/observability/SLO-SLI.md) to the ITIL Service Offerings in [`itsm/service-catalog.md`](itsm/service-catalog.md) and ServiceNow SLA definitions in [`servicenow/configuration-notes.md`](servicenow/configuration-notes.md).

| Service | SRE SLI & PromQL Expression | SRE SLO Target (`SLO-SLI.md`) | ITIL Service Offering (`service-catalog.md`) | ITIL SLA Target | ServiceNow SLA Definition & Schedule |
|---|---|---|---|---|---|
| **backend** (`return-refund-backend`) | **API Availability:**<br>`1 - (sum(rate(http_server_requests_seconds_count{service="backend",status=~"5.."}[30d])) / sum(rate(http_server_requests_seconds_count{service="backend"}[30d])))` | **$\ge 99.5\%$**<br>(30d rolling) | **SVC-01:** Return Submission & Tracking | **$\ge 99.5\%$** availability;<br>Error rate $< 1\%$ | **P1 Critical SLA:** 1 Hour MTTR, 24x7 Schedule.<br>Trigger: `ServiceDown` / `ErrorBudgetFastBurn` |
| **backend** (`return-refund-backend`) | **Read/General Latency (p95):**<br>`histogram_quantile(0.95, sum by (le)(rate(http_server_requests_seconds_bucket{service="backend",uri!~".*refund.*"}[30d])))` | **$< 300\text{ ms}$**<br>(30d rolling) | **SVC-01:** Return Submission & Tracking | p95 response time $< 300\text{ ms}$ | **P3 Moderate SLA:** 8 Hours MTTR, 8–5 Weekdays Schedule.<br>Trigger: `HighLatency` ($> 300\text{ ms}$) |
| **backend** (`return-refund-backend`) | **Refund Latency & Success Rate:**<br>`capsule_refund_processing_duration_seconds_bucket`<br>`capsule_refunds_processed_total{outcome="success"}` | **Latency $< 800\text{ ms}$**;<br>**Success $\ge 98.0\%$** | **SVC-01:** Return Submission & Tracking | Refund success $\ge 98.0\%$ | **P2 High SLA:** 4 Hours MTTR, 24x7 Schedule.<br>Trigger: Refund failures $> 2\%$ |
| **fraud-risk-service** | **Model Scoring Latency & Drift:**<br>`http_request_duration_seconds{service="fraud-risk-service"}`<br>`HighRiskPredictionRateDrift` PromQL | **Latency $< 500\text{ ms}$**;<br>Drift $< 3\times$ 24h baseline | **SVC-02:** Automated Fraud Risk Scoring | **$\ge 98.0\%$** availability;<br>Latency $< 500\text{ ms}$ | **P2 High SLA:** 4 Hours MTTR, 24x7 Schedule.<br>Trigger: `ServiceDown` (Graceful fallback active) |
| **notification-service** | **Service Availability & Delivery Rate:**<br>`capsule_notifications_sent_total{status="sent"}`<br>`http_server_requests_seconds_count{service="notification-service"}` | **Availability $\ge 99.5\%$**;<br>**Delivery $\ge 97.0\%$** | **SVC-03:** Multi-Channel Notification Dispatch | **$\ge 99.5\%$** availability;<br>Delivery $\ge 97.0\%$ | **P2 High SLA:** 4 Hours MTTR, 24x7 Schedule.<br>Trigger: `ServiceDown` (Async non-blocking) |
| **notification-service** | **Ingestion Latency (p95):**<br>`histogram_quantile(0.95, sum by (le)(rate(http_server_requests_seconds_bucket{service="notification-service"}[30d])))` | **$< 250\text{ ms}$**<br>(30d rolling) | **SVC-03:** Multi-Channel Notification Dispatch | Ingestion latency $< 250\text{ ms}$ | **P3 Moderate SLA:** 8 Hours MTTR, 8–5 Weekdays Schedule.<br>Trigger: `HighLatency` ($> 250\text{ ms}$) |
| **audit-service** | **Compliance Log Ingestion:**<br>`sum(rate(capsule_audit_events_written_total[30d]))`<br>`http_server_requests_seconds_count{service="audit-service"}` | **Availability $\ge 99.8\%$**;<br>**Latency $< 200\text{ ms}$** | **SVC-04:** Compliance & Audit Trail Logging | **$\ge 99.8\%$** availability;<br>Zero lost audit records | **P3 Moderate SLA:** 8 Hours MTTR, 8–5 Weekdays Schedule.<br>Trigger: `ServiceDown` (In-process fallback active) |
| **feedback-service** | **Feedback Intake & CSAT:**<br>`capsule_feedback_submitted_total`<br>`http_server_requests_seconds_count{service="feedback-service"}` | **Availability $\ge 99.0\%$**;<br>**Latency $< 350\text{ ms}$** | **SVC-05:** Post-Refund Customer Feedback | **$\ge 99.0\%$** availability;<br>Response within 24h | **P4 Low SLA:** 24 Hours (1 Day) MTTR, 8–5 Weekdays.<br>Trigger: `ServiceDown` or `HighLatency` |

---

## 4. Prometheus Alert → Incident Creation Workflow

Every rule in [`monitoring/prometheus/alerts.yml`](monitoring/prometheus/alerts.yml) is mapped to a specific ServiceNow Incident priority, configuration item (CI), assignment group, and SLA target.

### 4.1 Prometheus Alert to Incident Mapping Table

| Alert Name | Service (CI) | PromQL Condition & Threshold | Duration | Mapped Incident Priority | ServiceNow Assignment Group | ServiceNow SLA Target | Escalation & Fallback Rationale |
|---|---|---|---|---|---|---|---|
| `ServiceDown` | `backend` | `up{job="capsule-services", service="backend"} == 0` | `1m` | **P1 — Critical** | `L1 On-call Engineer (Ops)` | **1 Hour (24x7)** | No fallback exists. Core return submission and refund processing are completely halted. |
| `HighErrorRate` (critical) | `backend` | `5xx error rate > 15%` | `5m` | **P1 — Critical** | `L1 On-call Engineer (Ops)` | **1 Hour (24x7)** | Massive transactional failure. Depletes error budget in minutes. |
| `ErrorBudgetFastBurn` | `backend` | `burn rate > 14x over 5m` | `5m` | **P1 — Critical** | `L1 On-call Engineer (Ops)` | **1 Hour (24x7)** | Consumes 2% of monthly error budget in 1 hour; will exhaust total budget in ~2 days. |
| `ServiceDown` | `fraud-risk-service` | `up{job="capsule-services", service="fraud-risk-service"} == 0` | `1m` | **P2 — High** | `L2 Service Owner (Dev Lead)` | **4 Hours (24x7)** | **Graceful fallback:** `FraudRiskServiceClient.score()` catches exception and sets `riskBand=UNSCORED`. Returns continue. |
| `ServiceDown` | `notification-service` | `up{job="capsule-services", service="notification-service"} == 0` | `1m` | **P2 — High** | `L2 Service Owner (Dev Lead)` | **4 Hours (24x7)** | **Graceful fallback:** `dispatchNotification()` wraps client in `try/catch`. Database save already committed. |
| `HighRiskPredictionRateDrift` | `fraud-risk-service` | `HIGH risk band proportion > 3x 24h baseline` | `5m` (sustained > 30m) | **P2 — High** | `L2 Service Owner (Dev Lead)` | **4 Hours (24x7)** | ML model drift causing high false-positive rejections. Impacts warehouse processing speed. |
| `HighLatency` | `backend` | `p95 latency > 300ms` | `5m` | **P3 — Moderate** | `L1 On-call Engineer (Ops)` | **8 Hours (Business)** | Platform functional but degraded. Threatens read SLO. |
| `HighLatency` | `notification-service` | `p95 latency > 250ms` | `5m` | **P3 — Moderate** | `L1 On-call Engineer (Ops)` | **8 Hours (Business)** | Async workers lagging behind dispatch queue. |
| `HighLatency` | `audit-service` | `p95 latency > 200ms` | `5m` | **P3 — Moderate** | `L1 On-call Engineer (Ops)` | **8 Hours (Business)** | Slow audit writes to MongoDB. |
| `HighErrorRate` (warning) | Any service | `5xx error rate > 5%` | `5m` | **P3 — Moderate** | `L1 On-call Engineer (Ops)` | **8 Hours (Business)** | Elevated errors within manageable threshold. |
| `ErrorBudgetSlowBurn` | `backend`, `audit-service` | `burn rate > 3x over 1h` | `1h` | **P3 — Moderate** | `L1 On-call Engineer (Ops)` | **8 Hours (Business)** | Threatens 30-day budget over 10 days if unaddressed. |
| `HighMemorySaturation` | `backend`, `notification-service` | `JVM heap usage > 85%` | `10m` | **P3 — Moderate** | `L1 On-call Engineer (Ops)` | **8 Hours (Business)** | Risk of garbage collection pause or OOMKilled crash loop. |
| `ServiceDown` | `audit-service` | `up{job="capsule-services", service="audit-service"} == 0` | `1m` | **P3 — Moderate** | `L1 On-call Engineer (Ops)` | **8 Hours (Business)** | **Graceful fallback:** In-process MongoDB audit trail persists events; remote audit is supplemental. |
| `ServiceDown` | `feedback-service` | `up{job="capsule-services", service="feedback-service"} == 0` | `1m` | **P3 — Moderate** | `L1 On-call Engineer (Ops)` | **8 Hours (Business)** | Non-blocking post-refund feedback service; return workflow unaffected. |
| `HighMemorySaturation` | `feedback-service`, `fraud-risk` | `Memory saturation > 85%` | `10m` | **P4 — Low** | `L1 On-call Engineer (Ops)` | **24 Hours (Business)** | Secondary service compute pressure; no immediate risk. |
| `HighLatency` | `feedback-service` | `p95 latency > 350ms` | `5m` | **P4 — Low** | `L1 On-call Engineer (Ops)` | **24 Hours (Business)** | Minor latency in customer feedback questionnaire. |
| `ErrorBudgetSlowBurn` | `feedback-service` | `burn rate > 2x over 1h` | `1h` | **P4 — Low** | `L1 On-call Engineer (Ops)` | **24 Hours (Business)** | Non-critical service slow budget depletion. |

---

### 4.2 Automated Ingestion Payload Architecture

When a Prometheus alert triggers, Alertmanager formats the webhook payload and executes an HTTP `POST` to the ServiceNow Table API (`/api/now/table/incident`):

```json
{
  "short_description": "Prometheus Alert: ServiceDown on backend",
  "description": "Instance 10.244.1.42:8080 unreachable for > 1m. Expression: up{job=\"capsule-services\", service=\"backend\"} == 0. Impact: Core return processing halted.",
  "cmdb_ci": "return-refund-backend",
  "impact": "1",
  "urgency": "1",
  "priority": "1",
  "category": "Software",
  "subcategory": "Microservice Outage",
  "assignment_group": "L1 On-call Engineer (Ops)",
  "correlation_id": "prom_alert_backend_ServiceDown_48921",
  "work_notes": "Automated incident created by Prometheus Alertmanager webhook. Firing at 2026-09-27T02:15:00Z. Metrics dashboard: http://grafana:3000/d/capsule-backend"
}
```

### 4.3 Deduplication & State Synchronization
1. **Correlation Key (`correlation_id`):** Formed from `{{ .Labels.service }}_{{ .Labels.alertname }}`. If Prometheus fires multiple times during the alert condition, ServiceNow updates the existing active incident's work notes rather than generating duplicate ticket storms.
2. **Auto-Resolution Hook:** When the metric recovers and Prometheus fires `status: resolved`, Alertmanager sends a resolution webhook to ServiceNow. If the incident is in `State: New` or `In Progress`, it transitions to `State: Resolved` with resolution code `Solved Remotely (Metric Normalization)`.
3. **Escalation Notification:** If `Priority == 1`, ServiceNow business rules immediately trigger the notification rule (`p1-incident-created.png` documented in `servicenow/configuration-notes.md`), dispatching emergency SMS/email to the `L1 On-call Engineer (Ops)` group.

---

## 5. Observability-Driven Problem Management

While Incident Management focuses on rapid service restoration, **Problem Management** focuses on eliminating underlying flaws. Observability data provides the primary telemetry driving proactive problem detection before outages recur.

### 5.1 Three Observability Triggers for Problem Creation

```mermaid
flowchart LR
    A[Trigger 1: Alert Recurrence] -->|3+ alerts in 7 days| PRB[Open Problem Record in ServiceNow]
    B[Trigger 2: Chronic Error Budget Burn] -->|>25% budget drained without P1| PRB
    C[Trigger 3: Telemetry Degradation Trend] -->|JVM heap creep / connection pool leak| PRB
```

1. **Alert Recurrence Rule:**
   If the same Prometheus alert (`HighLatency`, `HighErrorRate`, or `HighMemorySaturation`) fires $\ge 3$ times on any single microservice within a 7-day rolling window, ServiceNow automatically correlates the incidents and generates a **Problem Record** (`PRB-XXXXX`), assigned to the `L2 Service Owner (Dev Lead)`.

2. **Chronic Error Budget Burn Rule:**
   If a service consumes $\ge 25\%$ of its 30-day error budget across transient warnings without suffering a catastrophic P1/P2 outage, SRE policy mandates opening a Problem ticket. This prevents "death by a thousand cuts" where flaky queries silently degrade user experience.

3. **Telemetry Degradation Trend (Grafana Analytics):**
   SREs review 14-day Grafana dashboard trends (`JVM Heap Used %`, `p95 Latency by Endpoint`). Persistent upward slopes (linear growth in heap post-garbage-collection) indicate unmanaged resource leaks that trigger proactive problem tickets before threshold breach.

---

### 5.2 Real Platform Case Studies: Telemetry to Problem Resolution

#### Case Study 1: MongoDB Connection Pool Exhaustion (PRB-00041 / KEDB-00041)
* **Observability Symptom:** Backend Grafana dashboard indicated repeated `HighLatency` warnings ($p95 > 300\text{ ms}$) during morning peak traffic (10:00–11:30 AM), followed on day 3 by a sudden `ErrorBudgetFastBurn` ($14\times$) and `ServiceDown` alert.
* **Incident Correlation:** Three separate P3 incidents (`INC0041021`, `INC0041452`, `INC0041890`) were logged within 4 days before the P1 outage (`INC0042710`).
* **Problem Action:** L1 linked all four incidents to a new Problem Record: `PRB-00041`.
* **5 Whys Root Cause Analysis:**
  * Full-collection `repository.findAll()` queries executed by `getOperationsAnalytics()` and `getInspectionQueue()` in `ReturnRequestService`.
  * Lack of MongoDB indexes on `stage` and `refundStatus`.
  * Exhaustion of Spring Data connection pool causing Spring Boot readiness probe failure.
* **KEDB Workaround:** Documented in `itsm/problem-management.md` KEDB-00041: Scale backend replicas or flush connections via temporary pod restart; throttle dashboard poll interval.
* **Permanent Remediation (Change Management):**
  * Submitted Normal Change `RFC-2026-N-012` to introduce compound indexes and server-side aggregation pipelines.
  * Monitored Grafana post-deployment: Backend connection pool utilization dropped from $100\%$ to $< 22\%$; $p95$ latency dropped from $850\text{ ms}$ to $112\text{ ms}$.

#### Case Study 2: Fraud Risk ML Prediction Drift (PRB-00055 / KEDB-00055)
* **Observability Symptom:** Prometheus alert `HighRiskPredictionRateDrift` fired on `fraud-risk-service`:
  $$\frac{\text{HIGH risk predictions (last 1h)}}{\text{Total predictions (last 1h)}} > 3 \times \text{24h Baseline}$$
* **Incident Handling:** Ticket `INC0043105` logged as P2. Warehouse inspectors reported that over $70\%$ of received items were being flagged for manual fraud review.
* **Problem Action:** SRE opened `PRB-00055` to analyze input feature distribution.
* **Root Cause:** A holiday promotion introduced high-value electronics return categories not represented in the training dataset (`v1.0.0`), skewing the model's tree splits.
* **KEDB Workaround:** Update `fraud-risk-config` ConfigMap in `k8s/configmaps/fraud-risk-configmap.yaml` to set `RISK_THRESHOLD_HIGH=0.85` (temporary sensitivity adjustment).
* **Permanent Remediation:** Retrained model on augmented dataset, published container `fraud-risk-service:v2.1.0`, and executed Standard Change `RFC-2026-S-047` to update `MODEL_VERSION=v2.1.0`. Firing alert cleared and distribution normalized.

---

## 6. End-to-End Closed-Loop Lifecycle

The following sequence details how telemetry flows seamlessly through ITIL practices to eliminate technical debt:

```mermaid
sequenceDiagram
    autonumber
    participant App as Microservice (backend)
    participant Prom as Prometheus & Alerts
    participant Graf as Grafana Dashboards
    participant SN_Inc as ServiceNow Incidents
    participant SN_Prb as ServiceNow Problems
    participant KEDB as KEDB Workaround
    participant CAB as Change Mgmt (RFC)
    participant CI as Jenkins & Kubernetes

    App->>Prom: Emits metrics (HTTP 5xx, latency, JVM)
    Prom->>Graf: Visualizes SLI & Error Budget Burn
    Prom->>SN_Inc: Alert fires: triggers Incident (P1-P4) via Webhook
    SN_Inc->>App: L1/L2 applies immediate remediation / workaround
    Note over SN_Inc,SN_Prb: 3 recurring alerts or chronic error budget burn
    SN_Inc->>SN_Prb: Correlates incidents into Problem Record
    SN_Prb->>SN_Prb: Conducts 5 Whys Root Cause Analysis
    SN_Prb->>KEDB: Publishes Known Error & emergency workaround
    SN_Prb->>CAB: Submits RFC with permanent code/config fix
    CAB->>CI: RFC Approved: Jenkins builds & deploys fix
    CI->>App: Deploys patched microservice to Kind cluster
    App->>Prom: Metrics normalize; Error budget burn stops
    Prom->>SN_Inc: Resolves active alerts
    SN_Prb->>SN_Prb: Closes Problem Record with verified telemetry
```

---

## 7. Cross-Reference Index

| Document | Path | Integration Relevance |
|---|---|---|
| **SRE SLOs & SLIs** | [`docs/observability/SLO-SLI.md`](docs/observability/SLO-SLI.md) | Authoritative PromQL expressions, 30-day targets, and burn rate definitions. |
| **Prometheus Alerts** | [`monitoring/prometheus/alerts.yml`](monitoring/prometheus/alerts.yml) | Exact alert triggers, severities, and metric expressions. |
| **Incident Management** | [`itsm/incident-management.md`](itsm/incident-management.md) | P1–P4 matrix, fallback evidence, and escalation timelines. |
| **Problem Management** | [`itsm/problem-management.md`](itsm/problem-management.md) | 5 Whys template, PRB-00041 RCA, and KEDB-00041 entry. |
| **Change Management** | [`itsm/change-management.md`](itsm/change-management.md) | Standard/Normal/Emergency change workflows and RFC-2026-N-012 / S-047 records. |
| **Service Catalog** | [`itsm/service-catalog.md`](itsm/service-catalog.md) | ITIL Service Offerings SVC-01 to SVC-05 and SLA targets. |
| **ServiceNow Config Notes** | [`servicenow/configuration-notes.md`](servicenow/configuration-notes.md) | Documentation of custom tables, roles, SLAs, catalog items, notification rules, CMDB dependency mapping, and reports. |
