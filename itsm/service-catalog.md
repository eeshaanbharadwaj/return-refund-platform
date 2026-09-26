# Service Catalog — CAP-19 Return/Refund Platform
**ITIL 4 · Version 1.0 · Owner: Platform Engineering**

---

## 1. Purpose & Scope

This catalog describes the IT service offerings provided by the CAP-19 return/refund
platform to internal consumers (operations teams, analysts, finance, compliance). Each
entry covers what the service does, which microservice(s) deliver it, SLA targets, and
the internal owner accountable for meeting those targets.

All five microservices in this repository are referenced below:
**backend**, **notification-service**, **audit-service**, **feedback-service**, and
**fraud-risk-service**.

---

## 2. Service Offerings

---

### SVC-01 · Return Submission & Tracking

**Description:**
The core service that enables creation, stage progression, and retrieval of customer
return requests through the complete lifecycle: REQUESTED → RECEIVED → INSPECTED →
REFUND_APPROVED → REFUNDED. Delivered by the **backend** service (Spring Boot, port
8080) backed by MongoDB. Includes the Ops inspection queue and the refund callback
integration point.

**Consumers:** Operations team (warehouse staff, analysts, frontend application)

**Key Capabilities:**
- Submit new return requests (`POST /api/returns`)
- Advance return stage one step at a time with strict lifecycle enforcement
- Record inspection outcomes (condition: GOOD / DAMAGED / MISSING_PARTS; disposition:
  RESALE / REFURBISH / DISPOSE)
- Apply analyst refund decisions (APPROVE / REJECT) and payment-gateway callbacks
- Retrieve all returns, individual returns, and the inspection queue

**SLA Targets:**

| Metric | Target |
|--------|--------|
| Availability | 99.5 % per calendar month |
| p95 API response time | < 300 ms (sourced from `HighLatency` alert threshold in `alerts.yml`) |
| Error rate | < 1 % (5xx responses over rolling 5-minute window) |
| 30-day error budget | 0.5 % error rate budget (`ErrorBudgetFastBurn` and `ErrorBudgetSlowBurn` alerts guard this) |

**Internal Owner:** Backend Service Owner (Dev Lead — Platform Engineering)

**Monitoring:** Prometheus alert group `backend-alerts`; Grafana dashboard "Backend SLO".
Key alerts: `ServiceDown`, `HighErrorRate`, `HighLatency`, `ErrorBudgetFastBurn`,
`ErrorBudgetSlowBurn`, `HighMemorySaturation`.

---

### SVC-02 · Automated Fraud Risk Scoring

**Description:**
Provides automated ML-based risk assessment for each return at the RECEIVED and
INSPECTED stages. The **fraud-risk-service** (Python/FastAPI, port 8085) scores a return
using a trained model (version controlled via the `MODEL_VERSION` key in the
`fraud-risk-config` ConfigMap at `k8s/configmaps/fraud-risk-configmap.yaml`). The
**backend**'s `FraudRiskServiceClient` calls this service and attaches a `riskScore`,
`riskBand` (LOW / MEDIUM / HIGH / UNSCORED), and top risk factors to each return record.

This service is designed with **graceful degradation**: if fraud-risk-service is
unavailable, `FraudRiskServiceClient` returns `riskBand=UNSCORED` and the return workflow
continues uninterrupted. This makes it a P2 service (not P1) from an incident management
perspective.

**Consumers:** Backend service (automated); analysts via the refund decision dashboard
(risk score and band are surfaced per return).

**Key Capabilities:**
- Real-time risk scoring on `POST /score` with 15 input features (orderId, reason,
  daysSinceDelivery, returnsByCustomerLast90Days, itemCategoryAvgAmount, etc.)
- Risk band classification: LOW / MEDIUM / HIGH / UNSCORED
- Top contributing risk factor explanations returned to callers
- Model hot-swap without image rebuild via `MODEL_VERSION` ConfigMap

**SLA Targets:**

| Metric | Target |
|--------|--------|
| Availability | 99.0 % per calendar month |
| p95 scoring latency | < 500 ms (upstream backend adds fraud-risk latency to its own SLO budget) |
| Model drift | `HighRiskPredictionRateDrift` alert must not fire for > 30 consecutive minutes without investigation |
| Graceful degradation | 100 % — backend must never fail a return due to fraud-risk-service unavailability |

**Internal Owner:** Data Science / ML Engineering Lead (fraud-risk-service)

**Monitoring:** Prometheus alert group `fraud-risk-service-alerts`. Key alert:
`HighRiskPredictionRateDrift`. Availability monitored via the `ServiceDown` alert
(`up{service="fraud-risk-service"} == 0`).

---

### SVC-03 · Customer Notification Delivery

**Description:**
Sends transactional email notifications to customers at each return lifecycle stage
transition. Delivered by the **notification-service** (port 8081). The **backend**
calls `NotificationServiceClient` at the end of each `ReturnRequestService` lifecycle
method (createReturnRequest, updateStatus, recordInspection, decideRefund,
applyRefundCallback). Notification types include: RETURN_CREATED, STATUS_UPDATED,
RETURN_INSPECTED, REFUND_APPROVED, REFUND_REJECTED.

Like fraud-risk-service, this service is **fail-safe**: `dispatchNotification()` in the
backend wraps all notification calls in `try/catch`. If notification-service is down,
the return workflow completes successfully and a WARN is logged. This makes it a P2
service.

**Consumers:** Customers (indirectly via email); internal teams (operations, analytics)
do not consume this service directly.

**Key Capabilities:**
- Deliver lifecycle notifications at all 5 return stage transitions
- Channel: EMAIL (current implementation)
- Recipient derived from `orderId` as `customer+{orderId}@capsule.local`
- Configurable endpoint via `NOTIFICATION_SERVICE_URL` in `capsule-config` ConfigMap

**SLA Targets:**

| Metric | Target |
|--------|--------|
| Availability | 99.5 % per calendar month |
| p95 notification delivery latency | < 250 ms (sourced from `HighLatency` alert threshold in `alerts.yml`) |
| Error rate | < 0.5 % (5xx responses) |
| Delivery guarantee | Best-effort (fire-and-forget from backend; no retry queue in current implementation) |

**Internal Owner:** Notification Service Owner (Platform Engineering)

**Monitoring:** Prometheus alert group `notification-service-alerts`. Key alerts:
`ServiceDown`, `HighErrorRate`, `HighLatency`, `ErrorBudgetFastBurn`,
`ErrorBudgetSlowBurn`, `HighMemorySaturation`.

---

### SVC-04 · Return Audit & Compliance Logging

**Description:**
Provides an immutable audit trail for every return lifecycle event (created, status
updated, inspection recorded, refund decided, refund callback applied, deleted). Audit
events are written in-process by `ReturnAuditTrailService` to MongoDB (primary path),
and also published to the **audit-service** (port 8082) via `AuditServiceClient` for
centralised compliance reporting. The `AUDIT_SERVICE_URL` is configured via the
`capsule-config` ConfigMap.

The in-process MongoDB write means audit logging is always available as long as the
backend and MongoDB are up — even when the remote audit-service pod is down. This is
the key reason `ServiceDown` on audit-service is classified P3, not P1 or P2.

**Consumers:** Compliance team, internal audit, operations management, regulators (via
exported reports from audit-service).

**Key Capabilities:**
- Log every return lifecycle event with actor, previous state, new state, and timestamp
- Retrieve full audit timeline per return request (`GET /api/returns/{id}/audit`)
- Centralised compliance reporting via audit-service REST API
- Retention and querying of audit events independent of live return data

**SLA Targets:**

| Metric | Target |
|--------|--------|
| Availability (in-process path via backend + MongoDB) | 99.5 % (tied to backend SLA) |
| Availability (remote audit-service) | 99.2 % per calendar month |
| p95 audit log write latency | < 200 ms (sourced from `HighLatency` alert threshold in `alerts.yml`) |
| Audit completeness | 100 % — no return lifecycle event may complete without an in-process audit record being written |
| Error rate (audit-service) | < 0.2 % (reflects the tighter 99.8 % error budget in `alerts.yml`: `/ 0.002` divisor vs. 0.005 for backend) |

**Internal Owner:** Audit Service Owner (Compliance Engineering)

**Monitoring:** Prometheus alert group `audit-service-alerts`. Key alerts: `ServiceDown`,
`HighErrorRate`, `HighLatency`, `ErrorBudgetFastBurn` (tighter budget: 99.8 % SLO),
`ErrorBudgetSlowBurn`, `HighMemorySaturation`.

---

### SVC-05 · Post-Return Feedback Collection

**Description:**
Collects structured customer feedback after a return is resolved. Delivered by the
**feedback-service** (port 8084, endpoint configured via `FEEDBACK_SERVICE_URL` in
`capsule-config` ConfigMap). Feedback is entirely post-refund and decoupled from the
return workflow — no return processing depends on this service. It is the lowest-priority
service in the platform (P4 incidents if it goes down).

**Consumers:** Operations management and product team (aggregated feedback for
continuous improvement); operations analytics dashboard.

**Key Capabilities:**
- Capture customer satisfaction ratings and qualitative comments after refund completion
- Surfaced in the operations analytics dashboard for trend analysis
- Configurable feedback endpoint via `FEEDBACK_SERVICE_URL` ConfigMap entry

**SLA Targets:**

| Metric | Target |
|--------|--------|
| Availability | 99.0 % per calendar month |
| p95 response time | < 350 ms (sourced from `HighLatency` alert threshold in `alerts.yml`) |
| Error rate | < 1 % (5xx responses; feedback-service has a 99 % SLO reflected in its 1 % error budget: `/ 0.010` divisor in `alerts.yml`) |
| Dependency | None — feedback-service has zero callers in the return or refund workflow path |

**Internal Owner:** Feedback / Product Analytics Owner (Product Engineering)

**Monitoring:** Prometheus alert group `feedback-service-alerts`. Key alerts:
`ServiceDown`, `HighErrorRate`, `HighLatency`, `ErrorBudgetFastBurn`,
`ErrorBudgetSlowBurn`, `HighMemorySaturation`.

---

## 3. SLA Summary Table

| Service | Delivered By | Availability Target | p95 Latency Target | Error Budget (30-day) | Owner |
|---------|-------------|--------------------|--------------------|----------------------|-------|
| SVC-01 Return Submission & Tracking | backend + MongoDB | 99.5 % | 300 ms | 0.5 % | Backend Service Owner |
| SVC-02 Automated Fraud Risk Scoring | fraud-risk-service | 99.0 % | 500 ms | 1.0 % | ML Engineering Lead |
| SVC-03 Customer Notification Delivery | notification-service | 99.5 % | 250 ms | 0.5 % | Notification Service Owner |
| SVC-04 Return Audit & Compliance Logging | audit-service + backend (in-process) | 99.2 % (remote) / 99.5 % (in-process) | 200 ms | 0.2 % (remote) | Audit Service Owner |
| SVC-05 Post-Return Feedback Collection | feedback-service | 99.0 % | 350 ms | 1.0 % | Product Analytics Owner |

---

## 4. Service Dependencies

```mermaid
flowchart TD
    FE[Frontend] --> BE[backend\nSVC-01]
    BE --> MDB[(MongoDB)]
    BE -->|fail-safe: UNSCORED fallback| FRS[fraud-risk-service\nSVC-02]
    BE -->|fail-safe: best-effort| NS[notification-service\nSVC-03]
    BE -->|in-process + supplemental| AS[audit-service\nSVC-04]
    BE -.->|post-refund only| FS[feedback-service\nSVC-05]

    style BE fill:#1a3a5f,stroke:#4a9eff,color:#fff
    style MDB fill:#1a4731,stroke:#2d9e60,color:#fff
    style FRS fill:#4f3a1a,stroke:#e0a052,color:#fff
    style NS fill:#2a1a4f,stroke:#9e52e0,color:#fff
    style AS fill:#1a3a3a,stroke:#2dd9d9,color:#fff
    style FS fill:#3a1a3a,stroke:#d952d9,color:#fff
```

**Legend:**
- Solid arrow: synchronous call (failure handled gracefully by caller)
- Dashed arrow: decoupled post-transaction call
- All arrows from backend to supporting services are fail-safe — backend never propagates
  a downstream failure back to the return submission caller
