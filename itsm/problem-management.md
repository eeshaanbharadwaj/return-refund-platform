# Problem Management — CAP-19 Return/Refund Platform
**ITIL 4 · Version 1.0 · Owner: Platform Engineering**

---

## 1. Purpose & Scope

Problem management prevents recurring incidents by identifying and eliminating their
underlying root causes. This document applies to the five CAP-19 microservices:
**backend**, **notification-service**, **audit-service**, **feedback-service**, and
**fraud-risk-service**, and their shared MongoDB datastore.

A **Problem** is the unknown root cause of one or more incidents. A **Known Error** is
a problem with a documented root cause and a workaround, even if the permanent fix has
not yet been deployed.

---

## 2. RCA Methodology — 5 Whys

We use the **5 Whys** method rather than a fishbone diagram for this platform because:

- The CAP-19 services are synchronous microservices with a relatively narrow call graph
  (backend → fraud-risk-service, notification-service, audit-service; no async brokers).
  Failure chains are mostly linear, which maps naturally to the 5 Whys chain-of-causation
  model.
- Fishbone is better suited for manufacturing-style environments with many parallel
  contributing categories (people, machines, methods, environment). Our failure modes
  are dominated by a small set of infrastructure and code categories.
- 5 Whys is faster to complete during post-incident review cycles.

---

## 3. RCA Template (5 Whys)

```
PROBLEM RECORD

Problem ID:       PRB-XXXXX
Title:
Linked Incidents: INC-XXXXX, INC-XXXXX
Date Opened:
Reported By:
Assigned To:
Status:           [ ] Open  [ ] Known Error  [ ] Resolved  [ ] Closed

PROBLEM STATEMENT
-----------------
Describe the observable symptom: which service, which alert, what user impact.

5 WHYS ANALYSIS
---------------
Why 1: Why did the incident occur?
  Answer:

Why 2: Why did [Why 1 answer] happen?
  Answer:

Why 3: Why did [Why 2 answer] happen?
  Answer:

Why 4: Why did [Why 3 answer] happen?
  Answer:

Why 5: Why did [Why 4 answer] happen?
  Answer (Root Cause):

ROOT CAUSE STATEMENT
--------------------
One-sentence summary of the underlying root cause.

CONTRIBUTING FACTORS
--------------------
- Factor 1
- Factor 2

PERMANENT FIX
-------------
Describe the code/config/infrastructure change that eliminates the root cause.
Linked Jira/GitHub issue:
Target release:

WORKAROUND (if permanent fix not yet deployed)
----------------------------------------------
Steps an operator can take right now to restore or maintain service.

KEDB Entry: [ ] Yes  [ ] No
```

---

## 4. Worked RCA Example — MongoDB Connection Pool Exhaustion Under Load

### Problem Record

| Field | Value |
|-------|-------|
| Problem ID | PRB-00041 |
| Title | Repeated backend ServiceDown / HighErrorRate triggered by MongoDB connection pool exhaustion during return submission spikes |
| Linked Incidents | INC0042710, INC0043021, INC0043187 |
| Date Opened | 2026-08-14 |
| Assigned To | Backend Service Owner (L2) |
| Status | Known Error (workaround active; permanent fix in-progress) |

### Problem Statement

Over three consecutive weeks, the `ServiceDown` and `HighErrorRate` (>15 %, critical)
alerts fired on the **backend** service during peak return submission windows (09:00–11:00
IST and 19:00–21:00 IST). Each incident lasted 8–22 minutes before auto-recovery. The
backend pods were running; the failure was a cascade from MongoDB becoming unreachable
due to connection pool exhaustion. The `ErrorBudgetFastBurn` alert (>14x) also fired in
two of the three incidents, indicating rapid depletion of the 30-day error budget.

### 5 Whys Analysis

**Why 1:** Why did `ServiceDown` fire on the backend service?

The backend's readiness probe (`GET /actuator/health/readiness`) was returning non-200
responses, causing Kubernetes to mark all pods as not-ready and remove them from the
Service endpoints.

**Why 2:** Why was the readiness probe failing?

Spring Boot's readiness indicator depends on the MongoDB health check. When Spring Data
MongoDB cannot acquire a connection from the driver's connection pool within the timeout,
the health check reports DOWN, which causes the readiness probe to fail.

**Why 3:** Why could Spring Data MongoDB not acquire a connection?

The MongoDB connection pool was exhausted: all connections in the pool were held open by
long-running aggregation queries issued by `getOperationsAnalytics()` and
`getInspectionQueue()`, which call `repository.findAll()` and load the entire
`ReturnRequest` collection into memory for in-memory computation.

**Why 4:** Why were those queries long-running during peak hours?

`getOperationsAnalytics()` and `getInspectionQueue()` both call `repository.findAll()`
with no pagination or index hints. As the collection grew (thousands of return records
accumulated over the pilot), full-collection scans became increasingly slow. During peak
hours multiple concurrent dashboard polls from the frontend triggered these scans
simultaneously.

**Why 5:** Why was there no pagination or connection pool limit guarding against this?

The `ReturnRequest` collection has no indexes defined for the analytics query fields (no
compound indexes on `stage`, `refundStatus`, `requestedAt`). The MongoDB connection pool
size was left at the Spring Data default (typically 100 connections) with no upper bound
on how long a `findAll()` could hold a connection. No query timeout was configured.

**Root Cause:** Unbounded `findAll()` queries in `getOperationsAnalytics()` and
`getInspectionQueue()` perform full-collection scans with no indexes, no pagination, and
no query timeout. Under concurrent load these scans exhaust the MongoDB connection pool,
causing the backend's health probe to fail and triggering a P1 `ServiceDown` alert.

### Contributing Factors

- No MongoDB indexes on `stage`, `refundStatus`, or `requestedAt` fields.
- Default Spring Data MongoDB connection pool with no `maxWaitTime` tuning.
- Frontend dashboard polls the analytics endpoint every 30 seconds without backoff.
- No circuit breaker or bulkhead between the analytics path and the core return
  submission path; both share the same MongoDB connection pool.

### Permanent Fix

1. Add compound MongoDB indexes: `{ stage: 1, refundStatus: 1 }` and `{ requestedAt: 1 }`.
2. Replace `repository.findAll()` in analytics and inspection queue with paginated MongoDB
   aggregation pipelines using `$group` and `$match` stages server-side.
3. Set `spring.data.mongodb.uri` connection options: `maxPoolSize=50`, `maxWaitTimeMS=2000`,
   `connectTimeoutMS=3000`, `socketTimeoutMS=5000`.
4. Separate the analytics MongoDB client from the transactional client using a dedicated
   Spring Data secondary `MongoClient` bean (read-preference: secondaryPreferred).

Linked issues: CAP-19-481 (indexes), CAP-19-482 (pagination), CAP-19-483 (pool tuning)
Target release: v2.4.0

---

## 5. Known Error Database (KEDB)

### KEDB Entry Format

```
KEDB-XXXXX
Title:
Related Problem: PRB-XXXXX
Affected Services:
Symptoms / Triggering Alerts:
Root Cause (known):
Workaround:
  Step 1:
  Step 2:
Permanent Fix Status:
Date Added:
Last Reviewed:
```

---

### KEDB-00041 — MongoDB Connection Pool Exhaustion (Backend)

| Field | Value |
|-------|-------|
| **KEDB ID** | KEDB-00041 |
| **Title** | Backend connection pool exhaustion caused by unbounded findAll() analytics queries |
| **Related Problem** | PRB-00041 |
| **Affected Services** | backend (primary), MongoDB |
| **Symptoms / Triggering Alerts** | `ServiceDown` (severity: critical, service: backend); `HighErrorRate` >15 % (critical) on backend; `ErrorBudgetFastBurn` >14x on backend; backend pods all failing readiness probe simultaneously |

**Root Cause (known):**
`getOperationsAnalytics()` and `getInspectionQueue()` in `ReturnRequestService` call
`repository.findAll()` with no pagination, index hints, or query timeout. Full-collection
scans under concurrent dashboard load exhaust the MongoDB connection pool, which causes
the Spring Boot readiness indicator to report DOWN.

**Workaround:**

1. Immediately: `kubectl scale deployment backend --replicas=0 -n capsule` then
   `kubectl scale deployment backend --replicas=2 -n capsule` to force MongoDB connection
   pool recreation and flush stuck connections.
2. If the above does not resolve within 2 minutes, restart the MongoDB pod:
   `kubectl delete pod -n capsule -l app=mongodb` — this will cause a brief P1 but
   clears all server-side connection state.
3. To prevent recurrence until the permanent fix ships: reduce frontend dashboard poll
   frequency from 30 s to 5 min via the `capsule-config` ConfigMap
   (`RETURN_SERVICE_URL` → update the frontend's polling interval via environment
   variable if exposed) or add an Nginx rate-limit rule in front of `/api/analytics`.

| Field | Value |
|-------|-------|
| **Permanent Fix Status** | In development — CAP-19-481/482/483; target v2.4.0 |
| **Date Added** | 2026-08-14 |
| **Last Reviewed** | 2026-09-10 |
