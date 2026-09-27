# CAP-19 Return & Refund Platform — ITIL 4 & ServiceNow Demo Guide

## Project Context

The **CAP-19 Return & Refund Management Platform** is a multi-tier microservices system coordinating customer returns, warehouse condition inspections, automated ML fraud risk scoring, refund disbursements, simulated multi-channel notifications, immutable audit trails, and post-refund customer feedback.

This demo covers the **ITSM Governance, ITIL 4 Service Management, and ServiceNow Configuration** (Capsule 9) built on top of the platform and integrated with the prior **SRE Observability & Alerting Stack** (Capsule 8).

> **The Core Premise:** The IT service being managed is **not** customer return processing itself, but the **operational reliability, governance, and business continuity of the return/refund platform**.

---

## System Architecture Context

```mermaid
flowchart LR
    subgraph Presentation
        FE[React Frontend]
    end

    subgraph CoreServices[CAP-19 Microservices]
        BE[backend :8080]
        FS[fraud-risk-service :8085]
        NS[notification-service :8081]
        AS[audit-service :8082]
        FBS[feedback-service :8084]
    end

    subgraph DataStore
        DB[(MongoDB 7 :27017)]
    end

    subgraph ITSMGovernance[ITIL 4 & ServiceNow ITSM Layer]
        INC[Incident Management<br/>P1-P4 & 24x7 SLAs]
        PRB[Problem Management<br/>5 Whys RCA & KEDB]
        CHG[Change Management<br/>Standard, Normal, Emergency CAB]
        CAT[Service Catalog<br/>SVC-01 to SVC-05]
    end

    FE --> BE
    FE --> FBS
    BE --> FS
    BE --> NS
    BE --> AS
    BE --> DB
    NS --> DB
    AS --> DB
    FBS --> DB

    CoreServices -.->|SLOs, Alerts & Outages| ITSMGovernance
```

---

## Why ITIL 4 & ServiceNow? (The Shift)

| Area | Without ITIL & ServiceNow (Ad-hoc Firefighting) | With ITIL 4 & ServiceNow (Structured Governance) |
|---|---|---|
| **Incident Triage** | Alerts flood chaotic Slack channels; nobody knows who is on-call; critical outages get lost. | Deterministic P1–P4 matrix; automated alert ingestion; L1 $\to$ L2 $\to$ L3 escalation ladder with strict acknowledgement timers. |
| **SLA Accountability** | "Fix it ASAP" — no measurable deadline, leading to customer churn and business friction. | Contractual SLA definitions (1h for P1 24x7; 4h for P2 24x7; 8h for P3 business hours) enforced by ServiceNow SLA engines. |
| **Recurring Failures** | Engineers restart crashed containers repeatedly without fixing root causes ("band-aid ops"). | 5 Whys Root Cause Analysis (RCA); Known Error Database (KEDB) workarounds; automated Problem ticket generation. |
| **Production Releases** | Developers push ad-hoc hotfixes straight to production pods, introducing cascade outages. | Formal Change Advisory Board (CAB) workflows; RFC risk scoring; separation of Standard, Normal, and Emergency changes. |
| **Service Boundaries** | Microservices operate as code repositories with ambiguous business ownership. | Formal Service Catalog (SVC-01 to SVC-05) mapping each service to clear owners, inputs, dependencies, and SLA targets. |

---

## Demo Agenda (15-Minute Presentation Flow)

```mermaid
timeline
    title 15-Minute ITIL & ServiceNow Demo Walkthrough
    00:00 - 02:00 : Part 1 - Architecture & The "Why"
    02:00 - 05:00 : Part 2 - ITIL 4 Process Framework (Docs)
    05:00 - 10:00 : Part 3 - ServiceNow Instance Tour (6 Categories)
    10:00 - 13:00 : Part 4 - End-to-End Live Incident Lifecycle
    13:00 - 15:00 : Part 5 - SRE to ITSM Integration & Defense Q&A
```

* **Part 1 (2 min):** Executive context — why platform reliability requires ITIL 4 governance.
* **Part 2 (3 min):** Review of the four core ITIL 4 process documents in [`itsm/`](../../itsm/).
* **Part 3 (5 min):** ServiceNow implementation walkthrough across all 6 capstone categories using screenshot evidence in [`servicenow/screenshots/`](../../servicenow/screenshots/).
* **Part 4 (3 min):** Walk through an end-to-end incident scenario: Prometheus alert $\to$ ServiceNow P1 Incident $\to$ Workaround $\to$ Problem Record $\to$ Normal RFC $\to$ CI/CD deployment.
* **Part 5 (2 min):** SRE SLO to ITIL SLA bridge (The Safety Buffer Principle) and Q&A defense.

---

## Part 1: ITIL 4 Process Framework

### 1. Incident Management ([`itsm/incident-management.md`](../../itsm/incident-management.md))
* **Grounded Priority Matrix (P1–P4):** Grounded directly in code-level fallback capabilities:
  * **P1 (Critical · 1h MTTR · 24x7):** Core return flow completely halted (`backend` down, MongoDB connection pool dead). No returns can be processed.
  * **P2 (High · 4h MTTR · 24x7):** Supporting service down, but platform degrades gracefully:
    * `fraud-risk-service` down: `FraudRiskServiceClient.java` catches exceptions and returns `riskBand=UNSCORED`; return progression continues safely.
    * `notification-service` down: `ReturnRequestService.java` wraps calls in non-blocking try-catch; DB state already committed.
  * **P3 (Medium · 8h MTTR · Business Hours):** Performance degradation or single secondary service failure (`HighLatency`, `ErrorBudgetSlowBurn`, `audit-service` or `feedback-service` down).
  * **P4 (Low · 24h MTTR · Business Hours):** Cosmetic/minor issues (`feedback-service` memory saturation).
* **Escalation Ladder:**
  * **L1 (On-call Ops):** 5-minute ack for P1, triage, initial runbook remediation.
  * **L2 (Dev Lead / Service Owner):** Deep code diagnosis, hotfix coordination.
  * **L3 (Platform Architect):** Cross-service architecture decisions, ECAB approvals.

### 2. Problem Management ([`itsm/problem-management.md`](../../itsm/problem-management.md))
* **5 Whys Methodology:** Selected over fishbone because synchronous microservices have linear failure chains.
* **Real Production Problem Record:** `PRB-00041` (MongoDB connection pool exhaustion due to unindexed `findAll()` analytics queries).
* **Known Error Record:** `KEDB-00041` documenting the immediate operational workaround (replica scale bounce / polling interval increase) while permanent indexing ships.

### 3. Change Management ([`itsm/change-management.md`](../../itsm/change-management.md))
* **Three Change Types:**
  * **Standard (Pre-approved):** `RFC-2026-S-047` — Updating ML model version (`MODEL_VERSION`) in `fraud-risk-configmap.yaml`. Zero downtime, automated rollback.
  * **Normal (Full CAB Review):** `RFC-2026-N-012` — Adding compound MongoDB indexes `{ stage: 1, refundStatus: 1 }` and `resolvedAt` schema migration.
  * **Emergency (ECAB Fast-Track):** `RFC-2026-E-003` — JVM memory limit patch for OOM-crashing pods.

### 4. Service Catalog ([`itsm/service-catalog.md`](../../itsm/service-catalog.md))
* 5 Domain Service Offerings with explicit SLAs:
  * `SVC-01`: Return Submission & Tracking (Backend) — 99.5% availability, p95 < 300 ms.
  * `SVC-02`: Automated Fraud Risk Scoring (Fraud-Risk-Service) — 98.0% availability, p95 < 500 ms.
  * `SVC-03`: Multi-Channel Notifications (Notification-Service) — 99.5% availability, p95 < 250 ms.
  * `SVC-04`: Compliance & Audit Trail Logging (Audit-Service) — 99.8% availability, p95 < 200 ms.
  * `SVC-05`: Post-Refund Customer Feedback (Feedback-Service) — 99.0% availability, p95 < 350 ms.

---

## Part 2: ServiceNow Configuration Walkthrough (The 6 Pillars)

Use the screenshots located in [`servicenow/screenshots/`](../../servicenow/screenshots/) alongside [`servicenow/configuration-notes.md`](../../servicenow/configuration-notes.md) to showcase the implementation:

### 1. Custom Tables (2 Domain Tables)
* **Show Screen:** `screenshots/tables/return-request-table.png`
  * **Talking Point:** "Here is the custom table `u_return_request` in the Global scope. It models the core domain entity with 12 fields including `order_id`, `reason`, `stage`, `amount`, `item_id`, and `risk_band`."
  * **Why:** Extends ServiceNow beyond generic IT ticketing into domain-aware operations.
* **Show Screen:** `screenshots/tables/fraud-risk-score-table.png`
  * **Talking Point:** "This is `u_fraud_risk_score` with 10 fields capturing ML inference results: `order_id`, `risk_score`, `risk_band`, `model_version`, and `evaluated_at`."
  * **Why:** Decouples heavy ML scoring audit trails from operational incident records.

### 2. Users, Groups & Role Tagging
* **Show Screen:** `screenshots/users/user-1.png`, `user-2.png`, `user-3.png`
  * **Talking Point:** "We configured three distinct personas mapping directly to our escalation tiers:
    * `L1 Engineer`: directly holds `itil` and `sn_problem_write` for first-response triage.
    * `L2 Engineer`: holds `sn_change_read`, `data_manager_user`, `cmdb_read` for root cause diagnosis and change approval.
    * `L3 Architect`: directly holds `problem_admin` and `itil` to govern KEDB approvals and architectural changes."
* **Show Screen:** `screenshots/groups/group-1.png`, `group-2.png`, `group-3.png`
  * **Talking Point:** "Users belong to dedicated functional groups: `L1 On-call Engineer (Ops)`, `L2 Service Owner (Dev Lead)`, and `L3 Platform Architect`. SLA routing and approval workflows assign to groups, never individuals."

### 3. SLA Definitions (P1–P4)
* **Show Screen:** `screenshots/sla-definations/p1-critical.png` & `p2-high.png`
  * **Talking Point:** "P1 Critical has a 1-hour resolution duration on a **24x7 schedule**. P2 High has a 4-hour duration, also on **24x7**. Both run around the clock because core return submission outages directly impact revenue."
* **Show Screen:** `screenshots/sla-definations/p3-moderate.png` & `p4-low.png`
  * **Talking Point:** "P3 Moderate (8h) and P4 Low (24h) use an **8-5 weekdays schedule** with retroactive pause enabled. Since secondary service degradation or feedback issues don't block order returns, the timer pauses outside business hours."

### 4. Service Catalog Item with Variables
* **Show Screen:** `screenshots/catalogs/request-manual-refund-review.png`
  * **Talking Point:** "We created the catalog item **'Request Return Platform Access'** in the Service Catalog under Hardware/Access. It features mandatory form variables: `user_role`, `justification`, and `environment` (Dev, Staging, Prod)."
  * **Why:** Self-service onboarding prevents uncontrolled credential sprawl and enforces audit trails.

### 5. Change Management Workflows
* **Show Screen:** `screenshots/change-management/normal-1.png` & `normal-2.png`
  * **Talking Point:** "This is Normal Change `RFC-2026-N-012` for our MongoDB indexing migration. Notice the CAB review state and the approval group routed to `L2 Service Owner (Dev Lead)`. It includes risk assessment, backout plan, and implementation steps."

### 6. Email Notification Rule
* **Show Screen:** `screenshots/Notifications/p1-incident-created.png`
  * **Talking Point:** "This notification rule fires instantly when `Priority is 1 - Critical`. It pushes alerts to the L1 On-call group. Only P1 sends instant interrupt notifications; P2–P4 use queue-based intake to prevent notification fatigue."

---

## Part 3: Live End-to-End Incident Story

Walk the audience through a real operational scenario linking telemetry to resolution:

```mermaid
sequenceDiagram
    autonumber
    actor Ops as L1 On-Call Engineer
    participant Prom as Prometheus (:9091)
    participant SN_Inc as ServiceNow Incidents
    participant KEDB as Known Error Database
    participant CAB as Change Advisory Board
    participant Jenkins as CI/CD Pipeline

    Note over Prom: 14:03 IST - MongoDB connection pool exhausted
    Prom->>Prom: Alert fires: ServiceDown on backend
    Prom->>SN_Inc: Webhook creates INC0042710 (Priority: P1 Critical)
    SN_Inc->>Ops: Email rule pushes immediate alert (5m ack timer)
    Ops->>SN_Inc: Acknowledges incident; checks KEDB-00041
    Ops->>Ops: Applies Workaround: Scales backend replicas to bounce pool
    Ops->>SN_Inc: Marks INC0042710 Resolved (14:28 IST - well within 1h SLA)
    Ops->>SN_Inc: Correlates 3 previous latency alerts into PRB-00041
    Note over SN_Inc: L2 conducts 5 Whys RCA: unindexed findAll() queries
    SN_Inc->>CAB: Submits Normal RFC-2026-N-012 for MongoDB compound indexes
    CAB->>CAB: CAB reviews risk & backout plan; approves change
    CAB->>Jenkins: Jenkins executes pipeline: deploys v2.4.0 with indexes
    Jenkins->>Prom: Metrics stabilize: latency drops to 112ms, connection pool <22%
```

**Talking Track:**
1. *"At 14:03, unindexed analytics queries exhaust the MongoDB connection pool."*
2. *"Prometheus evaluates `up{service="backend"} == 0` and fires `ServiceDown` after 1 minute."*
3. *"ServiceNow webhook ingests the alert and creates `INC0042710` as P1 Critical with a 1-hour 24x7 SLA timer."*
4. *"L1 Ops receives the immediate notification, checks `KEDB-00041`, and applies the documented workaround: scaling pod replicas to flush stuck connections."*
5. *"The incident is resolved at 14:28 (25 minutes total MTTR, well within the 1-hour SLA)."*
6. *"Because this alert fired 3 times this week, the system correlates it into Problem `PRB-00041`."*
7. *"L2 completes the 5 Whys RCA, files Normal Change `RFC-2026-N-012`, gets CAB approval, and Jenkins deploys the permanent indexing fix."*

---

## Part 4: SRE Observability to ITIL Integration

Refer to [`itsm/integration-map.md`](../../itsm/integration-map.md):

### 1. The Safety Buffer Principle ($\text{SLO} \le \text{SLA}$)

```mermaid
flowchart LR
    SLO[Internal SRE SLO<br/>99.5% Uptime<br/>Error Budget: 216 min/mo] -->|Alerts on Burn Rate| ENG[Engineering Action<br/>P1 MTTR: < 1 hour]
    ENG -->|Resolves Before Exhaustion| SLA[External ITIL SLA<br/>99.0% Guarantee<br/>SLA Breach Prevented]
```

* **Talking Point:** "SLOs are internal engineering goals. SLAs are contractual commitments. We set our SLOs strictly tighter than our SLAs. For example, our 30-day availability SLO gives us an error budget of 216 minutes. If a catastrophic failure occurs, our Prometheus `ErrorBudgetFastBurn` ($14\times$) alert pages on-call within 5 minutes. Because our ServiceNow P1 SLA guarantees resolution within 60 minutes, the engineer restores the service hours before our monthly error budget is breached."

### 2. Prometheus Alert to ServiceNow Mapping Summary

| Prometheus Alert | Firing Condition | Incident Priority | SLA Resolution Target | Rationale |
|---|---|---|---|---|
| `ServiceDown` (backend) | `up == 0` for 1m | **P1 Critical** | 1 Hour (24x7) | Core return processing down; zero fallback. |
| `ErrorBudgetFastBurn` (backend) | Burn rate $> 14\times$ | **P1 Critical** | 1 Hour (24x7) | Depletes monthly budget in ~2 days. |
| `ServiceDown` (fraud-risk) | `up == 0` for 1m | **P2 High** | 4 Hours (24x7) | Graceful fallback: returns proceed with `UNSCORED`. |
| `ServiceDown` (notification) | `up == 0` for 1m | **P2 High** | 4 Hours (24x7) | Graceful fallback: customer emails delayed, DB saved. |
| `HighLatency` (backend) | p95 $> 300\text{ ms}$ for 5m | **P3 Moderate** | 8 Hours (Business) | Platform functional but degraded. |
| `HighRiskPredictionRateDrift` | Drift $> 3\times$ baseline | **P2 High** | 4 Hours (24x7) | ML drift causing high false-positive rejections. |
| `HighMemorySaturation` (feedback) | Memory $> 85\%$ for 10m | **P4 Low** | 24 Hours (Business) | Non-critical service compute pressure. |

---

## Part 5: Anticipated Q&A & Evaluation Defense

### Q1: "Why is an outage on `fraud-risk-service` classified as P2 instead of P1?"
> **Answer:** "Because of the graceful fallback architecture implemented in `FraudRiskServiceClient.java` (lines 79–83). The client wraps HTTP calls in a try-catch block. If `fraud-risk-service` is unreachable or returns a 5xx error, it catches the exception and returns `RiskAssessment.unscored()`. The backend still allows the customer to submit the return and allows the warehouse inspector to progress the item. Return operations are not blocked; only automated fraud scoring is temporarily suspended, making it a high-priority P2 rather than a critical P1."

### Q2: "How do you prevent duplicate incidents in ServiceNow when Prometheus fires repeatedly?"
> **Answer:** "We use the `correlation_id` attribute in the Alertmanager webhook payload, formatted as `{{ .Labels.service }}_{{ .Labels.alertname }}`. ServiceNow checks for existing active incidents matching this correlation ID. If an active incident exists, it appends timestamped work notes rather than creating duplicate tickets. When the metric stabilizes and Prometheus sends `status: resolved`, an auto-resolution hook marks the incident resolved."

### Q3: "Why did you choose the 5 Whys RCA technique over a Fishbone Diagram?"
> **Answer:** "CAP-19 is composed of synchronous microservices with relatively narrow, linear call graphs (`backend` $\to$ `fraud-risk-service`, `notification-service`, `audit-service`). Our failure modes are dominated by specific code and infrastructure triggers (like connection pool starvation or memory exhaustion), which map naturally to the linear cause-and-effect chain of the 5 Whys. Fishbone diagrams are better suited for manufacturing or environments with many parallel human and environmental factors."

### Q4: "Why do P1/P2 SLAs run on 24x7 schedules while P3/P4 run on business hours?"
> **Answer:** "P1 and P2 represent core service outages or supporting failures that directly threaten customer returns and financial refund issuance, meaning business operations suffer immediate harm regardless of the hour. P3 and P4 represent performance degradation, cosmetic issues, or non-blocking feedback intake. Since the platform remains operational, resolving these during business hours minimizes on-call fatigue while maintaining operational stability."

---

## Demo Checklist & Preparation

- [ ] Open ServiceNow instance or verify screenshot deck in [`servicenow/screenshots/`](../../servicenow/screenshots/).
- [ ] Have [`itsm/incident-management.md`](../../itsm/incident-management.md) and [`itsm/integration-map.md`](../../itsm/integration-map.md) open in editor tabs.
- [ ] Have Grafana (`http://localhost:3001`) and Prometheus Alerts (`http://localhost:9091/alerts`) ready if demonstrating live telemetry alongside ServiceNow.
- [ ] Review the 5 Whys RCA story (`PRB-00041`) and Normal Change workflow (`RFC-2026-N-012`).
