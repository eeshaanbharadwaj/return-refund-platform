# Incident Management — CAP-19 Return/Refund Platform
**ITIL 4 · Version 1.0 · Owner: Platform Engineering**

---

## 1. Purpose & Scope

This document defines how operational incidents against the CAP-19 return/refund platform
are detected, classified, escalated, and resolved. "Incident" means any unplanned
interruption or degradation of a service offered by the five platform microservices:
**backend**, **notification-service**, **audit-service**, **feedback-service**, and
**fraud-risk-service**. Customer-facing returns workflows are the business impact lens;
the IT service being managed is the platform itself.

---

## 2. Priority Matrix

Priority is determined by **business impact** (can returns be submitted and refunds
issued?) combined with **service degradation scope** and the **graceful-fallback
behaviour already implemented** in the codebase.

| Priority | Name | Criteria | Example Alerts / Scenarios | Target Time-to-Resolve |
|----------|------|----------|---------------------------|------------------------|
| **P1** | Critical | Core return processing is completely unavailable. No new returns can be submitted or progressed. | `ServiceDown` on **backend** or MongoDB unreachable (backend cannot connect to `mongodb:27017`). `HighErrorRate` (>15 %) AND `ErrorBudgetFastBurn` (>14x) on **backend** simultaneously. | 1 hour |
| **P2** | High | A supporting service is down but the platform degrades gracefully — returns still process with reduced capability. | `ServiceDown` on **fraud-risk-service**: `FraudRiskServiceClient.score()` catches all exceptions and returns `RiskAssessment.unscored()`, so returns continue with `riskBand=UNSCORED`. `ServiceDown` on **notification-service**: `dispatchNotification()` catches all exceptions — returns save successfully, customers lose email updates only. `HighRiskPredictionRateDrift` firing for >30 min. | 4 hours |
| **P3** | Medium | Platform functional but performance degraded, SLO targets missed, or secondary service showing elevated errors. | `HighLatency` on **backend** (p95 > 300 ms). `HighLatency` on **notification-service** (p95 > 250 ms). `HighLatency` on **audit-service** (p95 > 200 ms). `HighErrorRate` (warning, >5 %) on any service. `ErrorBudgetSlowBurn` (>3x over 1 h) on **backend** or **audit-service**. `HighMemorySaturation` (JVM heap >85 %) on **backend** or **notification-service**. `ServiceDown` on **audit-service** or **feedback-service**. | 8 hours |
| **P4** | Low | Cosmetic or minor issues with no impact on return processing or refund issuance. | `HighMemorySaturation` on **feedback-service** or **fraud-risk-service** alone. `ErrorBudgetSlowBurn` on **feedback-service**. `HighLatency` on **feedback-service** (p95 > 350 ms). Single-pod restart with immediate recovery. Dashboard rendering issues. | 24–72 hours |

### Priority Rationale — Fallback Evidence

The following table explains why specific outages are classified below P1, based on failure
handling coded in this system:

| Scenario | Why NOT P1 | Code Evidence |
|----------|-----------|---------------|
| `fraud-risk-service` down | `FraudRiskServiceClient.score()` wraps every call in `try/catch`; failure returns `RiskAssessment.unscored()`. Returns continue; analysts see `riskBand=UNSCORED` and approve manually. | `FraudRiskServiceClient.java` lines 79–83 |
| `notification-service` down | `dispatchNotification()` wraps the client call in `try/catch`; the primary save/update has already committed before notification runs. | `ReturnRequestService.java` lines 125–133 |
| `audit-service` down | `ReturnAuditTrailService` writes events in-process to MongoDB. The HTTP call to the remote audit-service is supplemental; return workflows are unaffected. | `ReturnRequestService.java` — `auditTrailService.logCreated()` is in-process |
| `feedback-service` down | Feedback is post-refund and completely decoupled from the return workflow. No return or refund path calls it. | Architecture — no feedback-service callers in the return workflow |

---

## 3. Escalation Matrix

| Level | Role | Responsibility |
|-------|------|---------------|
| **L1** | On-call Engineer (Ops) | Acknowledge alert, triage, apply runbook remediation, classify priority |
| **L2** | Service Owner (Dev Lead) | Deep diagnosis, code-level investigation, hotfix deployment via Jenkins pipeline |
| **L3** | Platform Architect | Architecture decisions, cross-service root cause, major incident comms, vendor escalation |

### Time-to-Escalate Targets

| Priority | Acknowledge | L1 to L2 | L2 to L3 |
|----------|------------|----------|----------|
| P1 | 5 min | 20 min | 45 min |
| P2 | 15 min | 1 hour | 3 hours |
| P3 | 30 min | 3 hours | 8 hours (optional) |
| P4 | 2 hours | Next business day | N/A |

On-call rotation is managed via PagerDuty (or equivalent). Alert source is Prometheus
Alertmanager (`monitoring/prometheus/alerts.yml`). All `severity: critical` alerts page
immediately; `severity: warning` alerts post to `#cap19-alerts` Slack and escalate to
PagerDuty if unacknowledged within 30 minutes.

---

## 4. Incident Lifecycle

```mermaid
flowchart LR
    A([Detect]) --> B([Log])
    B --> C([Categorize])
    C --> D([Prioritize])
    D --> E([Diagnose])
    E --> F([Resolve])
    F --> G([Close])
```

| Stage | ITIL 4 Activity | CAP-19 Specific Action |
|-------|----------------|----------------------|
| **Detect** | Monitoring triggers alert | Prometheus alert fires; Alertmanager routes to PagerDuty or Slack |
| **Log** | Record incident | ServiceNow ticket created: alert name, timestamp, affected service, current metric value |
| **Categorize** | Classify by type | Availability / Performance / Security / Data Integrity; identify which of the 5 services is affected |
| **Prioritize** | Assign P1-P4 | Apply matrix in Section 2; check whether fallback behaviour is active before escalating to P1 |
| **Diagnose** | Root cause investigation | Grafana dashboards, kubectl logs -n capsule -l app={service}, JVM heap and thread dumps, MongoDB connection pool stats |
| **Resolve** | Restore service | Restart pod, scale deployment, rollback image via Jenkins, apply ConfigMap patch (e.g. update MODEL_VERSION in fraud-risk-config) |
| **Close** | Confirm and document | Alert clears in Prometheus, ticket closed, PIR scheduled for P1/P2 within 48 h |

---

## 5. Worked Incident Example

**Alert fired:** `ServiceDown` (severity: critical, service: backend)
**Detected at:** 14:03 IST

| Stage | Action | Owner | Time |
|-------|--------|-------|------|
| Detect | `up{job="capsule-services", service="backend"} == 0` fires after 1 min | Prometheus | 14:03 |
| Log | ServiceNow INC0042710: "Backend unreachable — all pods failing readiness probe" | L1 On-call | 14:05 |
| Categorize | Availability — core service (backend) | L1 On-call | 14:06 |
| Prioritize | P1 — no returns can be submitted or progressed | L1 On-call | 14:06 |
| Diagnose | kubectl logs shows MongoSocketReadException: connection refused to mongodb:27017; MongoDB pod was OOMKilled | L1 On-call | 14:12 |
| Resolve | kubectl delete pod mongodb-xxx -n capsule; pod reschedules; backend readiness probe /actuator/health/readiness recovers; ServiceDown alert clears | L1 On-call | 14:28 |
| Close | INC0042710 closed; PIR scheduled; HighMemorySaturation watch for MongoDB added to backlog | L2 Service Owner | 14:35 |

---

## 6. Communication Templates

### P1/P2 Initial Notification

```
INCIDENT [CAP-19 | P{priority}] — {alert_name} on {service}
Time detected: {timestamp IST}
Business impact: {one-line description}
Status: Investigating
Incident Commander: {name}
Next update in: 30 minutes
```

### Resolution Notification

```
RESOLVED [CAP-19 | P{priority}] — {alert_name} on {service}
Resolved at: {timestamp IST}
Total duration: {N} minutes
Preliminary root cause: {brief}
Post-Incident Review: {date/time} — mandatory for all P1/P2 incidents
```
