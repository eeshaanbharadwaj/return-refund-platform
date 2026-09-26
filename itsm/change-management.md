# Change Management — CAP-19 Return/Refund Platform
**ITIL 4 · Version 1.0 · Owner: Platform Engineering**

---

## 1. Purpose & Scope

This document defines how changes to the CAP-19 return/refund platform are requested,
assessed, approved, and implemented in a controlled manner that minimises risk to service
continuity. It covers all five microservices (**backend**, **notification-service**,
**audit-service**, **feedback-service**, **fraud-risk-service**), their shared MongoDB
datastore, Kubernetes manifests (`k8s/`), CI/CD pipeline (`Jenkinsfile`), monitoring
configuration (`monitoring/prometheus/alerts.yml`), and ConfigMaps.

---

## 2. Change Types

| Type | Definition | Approval Required | Lead Time |
|------|-----------|-----------------|-----------|
| **Standard** | Pre-approved, low-risk, frequently performed change with a documented procedure. Minimal assessment needed. | None (auto-approved by CAB pre-authorisation) | Same day |
| **Normal** | Non-emergency change requiring full CAB review due to meaningful risk, complexity, or cross-service impact. | CAB majority approval | 5 business days minimum |
| **Emergency** | Urgent fix required to restore a P1/P2 service or prevent imminent breach. Abbreviated process; retrospective CAB review within 48 h. | Emergency CAB (ECAB) — Service Owner + Architect; full CAB retrospective | Immediate |

---

## 3. RFC (Request for Change) Template

```
REQUEST FOR CHANGE (RFC)

RFC ID:             RFC-XXXXX
Change Type:        [ ] Standard  [ ] Normal  [ ] Emergency
Title:
Requested By:
Date Submitted:
Target Implementation Date:
Affected Services:  [ ] backend  [ ] notification-service  [ ] audit-service
                    [ ] feedback-service  [ ] fraud-risk-service  [ ] MongoDB
                    [ ] k8s manifests  [ ] Jenkinsfile  [ ] monitoring config

CHANGE DESCRIPTION
------------------
What is being changed and why?

JUSTIFICATION
-------------
Business or technical reason driving this change.

RISK ASSESSMENT
---------------
Risk Level: [ ] Low  [ ] Medium  [ ] High
Potential impact if the change fails:
Rollback plan:

IMPLEMENTATION PLAN
-------------------
Step 1:
Step 2:
Step 3:
Estimated downtime: [ ] None  [ ] Planned maintenance window  [ ] {N} minutes

TEST PLAN
---------
How will success be verified after the change?
Monitoring: Which Prometheus alerts to watch post-change?

ROLLBACK PLAN
-------------
Step-by-step instructions to revert this change within the maintenance window.

CAB APPROVAL
------------
Approved By:
Approval Date:
Notes:
```

---

## 4. Worked Examples by Change Type

---

### 4.1 Standard Change — Deploy Retrained Fraud Model (MODEL_VERSION ConfigMap Update)

**RFC-2026-S-047**

| Field | Value |
|-------|-------|
| Change Type | Standard |
| Title | Update fraud-risk-service MODEL_VERSION from v1 to v2 via ConfigMap |
| Affected Services | fraud-risk-service |
| Risk Level | Low |

**Description:**
The data science team has retrained the fraud scoring model and placed the new artefact
at the path expected by `MODEL_VERSION: "v2"`. The `fraud-risk-config` ConfigMap in
`k8s/configmaps/fraud-risk-configmap.yaml` is the sole mechanism by which pods select
which model version to load at startup (comment in the ConfigMap: "Update MODEL_VERSION,
then restart this Deployment to select an already-available retrained model without
rebuilding the service image"). No code changes are required.

**Justification:**
v2 model reduces false-positive HIGH risk band predictions (validated in staging).
Reduces analyst review overhead on incorrectly flagged low-value returns.

**Implementation Plan:**
1. `kubectl patch configmap fraud-risk-config -n capsule --type merge -p '{"data":{"MODEL_VERSION":"v2"}}'`
2. `kubectl rollout restart deployment/fraud-risk-service -n capsule`
3. `kubectl rollout status deployment/fraud-risk-service -n capsule` — wait for all pods ready.

**Verification:**
- Prometheus: confirm `HighRiskPredictionRateDrift` does not fire in the 30 min post-deploy.
- Check `/actuator/health` on fraud-risk-service pods returns `{"status":"UP"}`.
- Spot-check 5 return records in the analyst dashboard: risk bands should be populated
  (not `UNSCORED`) and the HIGH rate should be within expected range.

**Rollback:**
1. `kubectl patch configmap fraud-risk-config -n capsule --type merge -p '{"data":{"MODEL_VERSION":"v1"}}'`
2. `kubectl rollout restart deployment/fraud-risk-service -n capsule`

**Estimated downtime:** None — rolling restart; during restart the backend's
`FraudRiskServiceClient` falls back to `riskBand=UNSCORED` (existing graceful degradation).

---

### 4.2 Normal Change — Schema Change to ReturnRequest (Add `resolvedAt` Field)

**RFC-2026-N-012**

| Field | Value |
|-------|-------|
| Change Type | Normal |
| Title | Add `resolvedAt` (LocalDate) field to ReturnRequest MongoDB document |
| Affected Services | backend, audit-service, frontend |
| Risk Level | Medium |

**Description:**
Product requirement CAP-19-390 requires tracking the date a return was fully resolved
(reached `REFUNDED` stage). A new `resolvedAt` field (nullable LocalDate) is to be added
to the `ReturnRequest` model. MongoDB's schemaless nature means existing documents are
not broken, but the backend, the audit-service event schema, and the frontend analytics
view all need coordinated updates.

**Justification:**
Operations team needs an accurate "time-to-resolution" metric in the analytics dashboard
(`getOperationsAnalytics()`). Currently, `avgDays` is computed from `requestedAt` to
"today" which overstates open items. `resolvedAt` enables accurate closed-return
processing time.

**Risk Assessment:**
- Medium risk: three services need coordinated deployment. Incorrect rollout order could
  cause audit-service to log null `resolvedAt` in events.
- Rollback is straightforward — field is nullable; removing it from code doesn't corrupt
  existing documents.

**Implementation Plan:**
1. Deploy backend v2.3.1: add `resolvedAt` field to `ReturnRequest` model; set it in
   `applyRefundCallback()` when `status=SUCCESS`.
2. Deploy audit-service v1.4.0: update event schema to include `resolvedAt` in
   `REFUND_CALLBACK` audit log entries.
3. Deploy frontend v3.1.0: update `getOperationsAnalytics()` response handler to display
   `resolvedAt`-based processing time.
4. Run database migration script `scripts/migrate-resolvedat.js` to backfill
   `resolvedAt` for existing `REFUNDED` documents using their `inspectedAt` date as
   a proxy.

**Test Plan:**
- Integration test: submit a return, advance through all stages to `REFUNDED`, verify
  `resolvedAt` is populated in the MongoDB document.
- Verify `HighErrorRate` and `HighLatency` alerts do not fire on backend or audit-service
  post-deploy.
- Verify analytics dashboard shows updated "Avg processing time" KPI.

**CAB Lead Time:** 5 business days.

---

### 4.3 Emergency Change — Hotfix for Backend HighErrorRate Critical (P1 Incident)

**RFC-2026-E-003**

| Field | Value |
|-------|-------|
| Change Type | Emergency |
| Title | Hotfix: backend returns HTTP 500 on all POST /api/returns requests due to NullPointerException in createReturnRequest |
| Linked Incident | INC0044901 (P1) |
| Affected Services | backend |
| Risk Level | High (emergency deployment; abbreviated testing) |

**Description:**
A P1 incident was raised at 21:47 IST. All `POST /api/returns` requests are returning
HTTP 500. The `HighErrorRate` (>15 %, critical) alert fired on backend, immediately
followed by `ErrorBudgetFastBurn` (>14x). Root cause identified by L2 within 15 minutes:
a NullPointerException in `createReturnRequest()` introduced by the v2.3.0 release
earlier that day — a null-check for `input.getAmount()` was removed in a refactor,
and production data contains return requests submitted without an amount.

**Implementation Plan:**
1. L2 engineer applies one-line fix to `ReturnRequestService.createReturnRequest()`:
   restore null-check `returnRequest.setAmount(input.getAmount() != null ? input.getAmount() : 0.0)`.
2. Jenkins emergency pipeline triggered (bypass normal PR review; L3 Architect approves
   directly in GitHub): `Jenkinsfile` emergency-deploy stage targets the `capsule`
   namespace directly.
3. `kubectl rollout status deployment/backend -n capsule` — verify rollout completes.
4. Confirm `HighErrorRate` and `ErrorBudgetFastBurn` alerts clear in Prometheus within
   5 minutes of deploy.

**ECAB Approvers:**
- Backend Service Owner (L2): approved verbally + async GitHub approval at 22:03 IST
- Platform Architect (L3): approved at 22:05 IST

**Rollback Plan:**
`kubectl rollout undo deployment/backend -n capsule` — reverts to previous image (v2.2.x).

**Retrospective:** Full CAB retrospective review scheduled within 48 hours to assess why
the null-check was dropped in v2.3.0 and strengthen pre-deploy integration tests for
the `createReturnRequest` path.

---

## 5. CAB Approval Flow

```mermaid
flowchart TD
    RFC([RFC Submitted]) --> CT{Change Type?}

    CT -->|Standard| SA[Pre-approved by CAB\nno meeting required]
    SA --> SIMPL[Implement per\nstandard procedure]
    SIMPL --> SVERIFY[Verify + Close RFC]

    CT -->|Normal| CAB_REV[CAB Review\nmeeting scheduled\nmin 5 business days]
    CAB_REV --> CAB_VOTE{CAB Vote}
    CAB_VOTE -->|Approved| NIMPL[Schedule implementation\nin maintenance window]
    CAB_VOTE -->|Rejected| REWORK[Return to requester\nfor rework]
    NIMPL --> NVERIFY[Verify + Post-change review]

    CT -->|Emergency| ECAB[ECAB — Service Owner\n+ Architect approve\nasync/verbally]
    ECAB --> EIMPL[Implement immediately\nabbreviated testing]
    EIMPL --> EVERIFY[Verify alerts clear]
    EVERIFY --> ECAB_RETRO[Full CAB retrospective\nwithin 48 h]

    style SA fill:#1a4731,stroke:#2d9e60,color:#fff
    style CAB_VOTE fill:#1a3a4f,stroke:#4a9eff,color:#fff
    style ECAB fill:#4f1a1a,stroke:#e05252,color:#fff
    style ECAB_RETRO fill:#4f3a1a,stroke:#e0a052,color:#fff
```

### CAB Membership

| Role | Normal Change | Emergency Change (ECAB) |
|------|-------------|------------------------|
| Platform Architect | Chair / Approver | Mandatory approver |
| Backend Service Owner | Approver | Mandatory approver |
| Supporting Service Owners (notification / audit / feedback / fraud-risk) | Approver (if their service is in scope) | Notified retrospectively |
| Ops / SRE Lead | Approver | Notified retrospectively |
| Security Lead | Approver (schema/auth changes) | Notified retrospectively |
