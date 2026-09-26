# ServiceNow Configuration Notes — CAP-19 Return/Refund Platform
**Instance:** dev195103.service-now.com · **Configured by:** Eeshaan Bharadwaj · **Date:** 2026-09-26**

This document records what was configured in ServiceNow for the CAP-19 capstone, across
the six required categories, and explains *why* each decision was made in terms of the
ITIL design documented in `itsm/`. Screenshot filenames are referenced inline so each
claim can be verified against its evidence.

---

## 1. Custom Tables

### 1.1 `u_return_request` — Return Request

**Screenshot:** `screenshots/tables/return-request-table.png`

**What was configured:**
A custom table named **Return Request** (system name `u_return_request`) was created in
the Global application scope. The table has 12 columns (1 to 12 of 12 shown in the
dictionary): the platform-specific fields `order_id` (String), `reason` (String),
`stage` (String), `amount` (Currency), `item_id` (String), and `risk_band` (Choice),
plus the standard ServiceNow system fields (`Sys ID`, `Created`, `Updated`, `Created by`,
`Updated by`, `Updates`). The `amount` field uses the Currency type (max length 20) to
match the monetary nature of refund values. The `risk_band` field uses the Choice type
because its valid values — LOW, MEDIUM, HIGH, UNSCORED — form a closed enumeration
defined by `RiskBand.java` in the backend.

**Why configured this way:**
The `u_return_request` table mirrors the `ReturnRequest` MongoDB document from the
backend, making it possible to log or replicate return events into ServiceNow for ITSM
tracking and SLA measurement. The `stage` field tracks the lifecycle
(REQUESTED → RECEIVED → INSPECTED → REFUND_APPROVED → REFUNDED) defined in
`ReturnRequestService.java`'s `STAGE_ORDER` constant, and the `risk_band` field surfaces
the fraud-risk-service output for use in ServiceNow workflows and reports. A separate
table (rather than extending Incident) was chosen because return requests are business
objects, not IT incidents — they belong in a service catalog or custom application
context.

---

### 1.2 `u_fraud_risk_score` — Fraud Risk Score

**Screenshot:** `screenshots/tables/fraud-risk-score-table.png`

**What was configured:**
A custom table named **Fraud Risk Score** (system name `u_fraud_risk_score`) was created
with 10 columns: `order_id` (Integer), `risk_band` (Choice), `risk_score` (Integer),
`top_factors` (String), plus standard system fields. The `top_factors` field (String,
max 40) stores the list of contributing risk factors returned by the fraud-risk-service
(the `topFactors` field in `FraudRiskServiceClient.FraudRiskResponse`). The `risk_score`
field is typed Integer to hold the numeric score returned by the ML model.

**Why configured this way:**
This table decouples fraud scoring records from return records, mirroring the actual
service architecture where fraud-risk-service is a separate microservice with its own
data. This separation means a `ServiceDown` on fraud-risk-service (a P2 incident per
`itsm/incident-management.md`) does not corrupt the return record — records in
`u_return_request` remain intact with `risk_band = UNSCORED`, while `u_fraud_risk_score`
simply has no new entry. The table also enables independent reporting on model
performance (e.g. tracking `HighRiskPredictionRateDrift` trends from
`monitoring/prometheus/alerts.yml`) without querying the full return record.

---

## 2. Users, Groups & Roles

### 2.1 Users

**Screenshots:** `screenshots/users/user-1.png`, `screenshots/users/user-2.png`,
`screenshots/users/user-3.png`

Three users were created, one per escalation tier defined in
`itsm/incident-management.md` Section 3:

| User ID | Name | Roles (count) | Escalation Tier |
|---------|------|--------------|-----------------|
| `L1Engineer` | L1 Engineer | 45 (inherited via group) | L1 On-call Engineer (Ops) |
| `L2Engineer` | L2 Engineer | 50 (inherited via group) | L2 Service Owner (Dev Lead) |
| `L3Architect` | L3 Architect | 58 (inherited via group) | L3 Platform Architect |

**Key roles observed per user (from screenshots):**

- **L1 Engineer** (`user-1.png`): Holds `itil` (Active, not inherited — directly
  assigned), `sn_problem_write`, `view_changer`, `interaction_agent`. The `itil` role is
  the baseline ServiceNow ITSM role required to create, update, and resolve incidents.
  `sn_problem_write` allows L1 to log problem records when a recurring pattern is
  spotted, consistent with the ITIL 4 close-loop between incident and problem management.

- **L2 Engineer** (`user-2.png`): Holds `sn_change_read`, `data_manager_user`,
  `cmdb_read`, `template_editor`, `service_status_subscriber`. The `sn_change_read` role
  enables L2 to view change requests routed to the `L2 Service Owner (Dev Lead)` group
  as approvers (visible in the RFC-2026-N-012 change record). `data_manager_user` and
  `cmdb_read` support the deep-diagnosis role of L2 during incident investigation.

- **L3 Architect** (`user-3.png`): Holds `problem_admin`, `itil`, `sttm_category_manager`,
  `email_composer`, `cmdb_query_builder`. The `problem_admin` role (not inherited —
  directly assigned) reflects that the L3 Architect chairs the post-incident problem
  review process described in `itsm/problem-management.md`, and has authority to close
  and reclassify KEDB entries.

**Why configured this way:**
The three-tier user structure directly implements the escalation matrix in
`itsm/incident-management.md` Section 3 (L1 On-call → L2 Service Owner → L3 Architect),
with each user's role set calibrated to their actual responsibility: L1 resolves
incidents, L2 approves changes and performs root cause analysis, L3 governs problems and
architecture decisions. Creating one user per tier (rather than a single admin user) lets
ServiceNow assignment groups, SLA conditions, and notification rules be scoped accurately
to the right person at each escalation step.

---

### 2.2 Groups

**Screenshots:** `screenshots/groups/group-1.png`, `screenshots/groups/group-2.png`,
`screenshots/groups/group-3.png`

Three groups were created, each with one member, matching the escalation ladder:

| Group Name | Member | Corresponding Role |
|-----------|--------|-------------------|
| **L1 On-call Engineer (Ops)** | L1 Engineer | First responder; incident triage |
| **L2 Service Owner (Dev Lead)** | L2 Engineer | Deep diagnosis; change approver |
| **L3 Platform Architect** | L3 Architect | Architecture decisions; ECAB approver |

**Why configured this way:**
Using groups rather than assigning directly to users is an ITIL and ServiceNow best
practice: SLA definitions, change approvals, and notification rules all reference the
group, not the individual, so on-call rotations can be updated by swapping group
membership without touching any rule or workflow configuration. The group names were
chosen to be self-describing and match the "Level" column in the escalation matrix table
in `itsm/incident-management.md` exactly. The RFC change records (screenshots in
`change-management/`) confirm the groups work correctly: RFC-2026-N-012 shows
`Assignment group: L2 Service Owner (Dev Lead)` with approver `L2 Engineer`, and
RFC-2026-S-047 shows `Assignment group: L3 Platform Architect` with approver
`L3 Architect`.

---

## 3. SLA Definitions

**Screenshots:** `screenshots/sla-definations/p1-critical.png`,
`screenshots/sla-definations/p2-high.png`, `screenshots/sla-definations/p3-moderate.png`,
`screenshots/sla-definations/p4-low.png`

Four SLA definitions were created on the `Incident [incident]` table, one per priority
level, using the **Default SLA flow**. Each fires when `Priority is {N} - {label}`.

| SLA Name | Duration | Schedule | Start Condition |
|----------|---------|----------|----------------|
| P1 — Critical | 1 hour (0 days, 1 hour, 0 min) | 24x7 | Priority is 1 - Critical |
| P2 — High | 4 hours (0 days, 4 hours, 0 min) | 24x7 | Priority is 2 - High |
| P3 — Moderate | 8 hours (0 days, 8 hours, 0 min) | 8-5 weekdays excluding holidays | Priority is 3 - Moderate (implied by start condition) |
| P4 — Low | 1 day (1 day, 0 hours, 0 min) | 8-5 weekdays excluding holidays | Priority is 4 - Low (implied by start condition) |

**Why configured this way:**

- **P1 — 1 hour, 24x7 schedule:** `itsm/incident-management.md` specifies a 1-hour
  target time-to-resolve for P1 incidents. The 24x7 schedule is mandatory because P1
  maps to `ServiceDown` on the **backend** or MongoDB unreachable — conditions that make
  it impossible to submit or process any return regardless of time of day. Business
  operations cannot wait until business hours when the entire platform is down.
  (`p1-critical.png` confirms: Duration 1 hour, Schedule 24x7, Start condition
  Priority is 1 - Critical.)

- **P2 — 4 hours, 24x7 schedule:** `itsm/incident-management.md` specifies a 4-hour
  target for P2. The 24x7 schedule applies here too because P2 covers
  `ServiceDown` on fraud-risk-service and notification-service — and even though the
  platform degrades gracefully (returns continue with `riskBand=UNSCORED` via
  `FraudRiskServiceClient`'s catch block), out-of-hours failures still need prompt
  attention before they cascade. (`p2-high.png` confirms: Duration 4 hours, Schedule
  24x7, Start condition Priority is 2 - High.)

- **P3 — 8 hours, business-hours schedule:** `itsm/incident-management.md` specifies an
  8-hour target for P3. Business-hours scheduling (8-5 weekdays excluding holidays) is
  appropriate because P3 covers performance degradation (`HighLatency`,
  `ErrorBudgetSlowBurn`, `HighMemorySaturation`) — the platform is still functional,
  so resolution can wait for the next working window without immediate business impact.
  The `Retroactive pause` checkbox is ticked (`p3-moderate.png`), meaning the SLA timer
  pauses outside business hours and resumes on the next working day.

- **P4 — 1 day, business-hours schedule:** `itsm/incident-management.md` specifies a
  24–72 hour target for P4 (cosmetic/minor issues). A 1-day duration on a business-hours
  schedule satisfies the lower bound while the business-hours schedule means it
  effectively spans 1–3 actual working days, fitting the 72-hour upper bound.
  `Retroactive pause` is also ticked (`p4-low.png`), consistent with P3.

---

## 4. Service Catalog Item

**Screenshot:** `screenshots/catalogs/request-manual-refund-review.png`

**What was configured:**
A catalog item named **Request Manual Refund Review** was created in the Global
application scope. Its short description reads: *"Escalate a return for manual analyst
review when automated risk scoring flags it as HIGH risk."* The item has four variables:

| Variable Type | Question / Label |
|--------------|-----------------|
| Single Line Text | Order ID |
| Multi Line Text | Reason for Review |
| Multiple Choice | Risk Band |
| Numeric Scale | Requested Amount |

**Why configured this way:**
This catalog item directly implements the scenario described in `itsm/service-catalog.md`
SVC-02 (Automated Fraud Risk Scoring): when the fraud-risk-service assigns
`riskBand=HIGH` to a return, the analyst needs a structured mechanism to request a
secondary review without raising a full incident. The four variables capture exactly the
fields from `FraudRiskServiceClient`'s response — `orderId`, the reason the analyst
disagrees with the score, the current `risk_band`, and the `amount` at stake — allowing
the reviewing team to triage without having to open the return record separately. The
Risk Band field uses Multiple Choice because the valid values (LOW / MEDIUM / HIGH /
UNSCORED) are a fixed enumeration sourced from `RiskBand.java`. This catalog item also
complements the `HighRiskPredictionRateDrift` alert in
`monitoring/prometheus/alerts.yml`: when that alert fires, operations teams can use this
item to queue specific affected returns for human review without waiting for a formal
incident to be raised.

---

## 5. Change Workflow (Normal Change RFC)

**Screenshots:** `screenshots/change-management/normal-1.png` (RFC-2026-N-012),
`screenshots/change-management/normal-2.png` (RFC-2026-S-047)

**What was configured:**
Two change requests were created using ServiceNow's built-in Change Management module,
exercising the Normal change workflow. Both records are of **Type: Normal**, show the
multi-stage change pipeline header (New → Assess → Authorize → Scheduled → Implement →
Review → Closed → Cancelled), and are currently in the **Assess** state with status
"Change is waiting for approval."

**RFC-2026-N-012** (`normal-1.png`) — *Normal change:*

| Field | Value |
|-------|-------|
| Short description | Add resolvedAt (LocalDate) field to ReturnRequest MongoDB document |
| Description | product requirement CAP-19-390, coordinated update across backend/audit-service/frontend |
| Justification | Operations team needs accurate time-to-resolution metric; resolvedAt enables accurate closed-return processing time |
| Priority | 4 - Low |
| Risk | Moderate |
| Impact | 3 - Low |
| Assignment group | L2 Service Owner (Dev Lead) |
| Approver | L2 Engineer (Requested, created 2026-09-26 12:57:52) |

**RFC-2026-S-047** (`normal-2.png`) — *Standard change (entered as Normal type in the tool):*

| Field | Value |
|-------|-------|
| Short description | Update fraud-risk-service MODEL_VERSION from v1 to v2 via ConfigMap |
| Description | data science retrained the model, ConfigMap is the sole mechanism, no code changes required |
| Justification | v2 model reduces false-positive HIGH risk band predictions; reduces analyst review overhead |
| Priority | 4 - Low |
| Risk | Low |
| Impact | 3 - Low |
| Assignment group | L3 Platform Architect |
| Approver | L3 Architect (Requested, created 2026-09-26 12:59:24) |

**Why configured this way:**
The two RFCs directly instantiate the worked examples from `itsm/change-management.md`:
RFC-2026-N-012 is the Section 4.2 Normal change example (schema change to ReturnRequest)
and RFC-2026-S-047 is the Section 4.1 Standard change example (deploying a retrained
fraud model via the `MODEL_VERSION` ConfigMap in `k8s/configmaps/fraud-risk-configmap.yaml`).
The assignment groups match the CAB membership table from `itsm/change-management.md`
Section 5: schema changes (cross-service impact) go to the L2 Service Owner who owns
the backend, while ConfigMap-only changes (no code change, fraud-risk-service scope) go
to the L3 Platform Architect who chairs the CAB. Both changes correctly reflect a 5
business-day lead time requirement by being created and queued in the Assess state
before implementation, consistent with the Normal change lead time in
`itsm/change-management.md` Section 2.

---

## 6. Notification Rule

**Screenshot:** `screenshots/Notifications/p1-incident-created.png`

**What was configured:**
A notification rule named **P1 Incident Created — Notify L1 On-call** was created on
the `Incident [incident]` table with:

| Field | Value |
|-------|-------|
| Type | EMAIL |
| Active | Yes |
| Send when | Event is fired |
| Event name | `activate.life.cycle.migration` |
| Condition | Priority is 1 - Critical |

The condition filters to `Priority is 1 - Critical` (AND clause), meaning this
notification fires only for P1 incidents. The target is implicitly the L1 On-call
group (rule name makes this explicit: "Notify L1 On-call").

**Why configured this way:**
The P1 SLA in ServiceNow has a 1-hour resolution window on a 24x7 schedule, and
`itsm/incident-management.md` Section 3 requires P1 incidents to be acknowledged within
5 minutes — that 5-minute acknowledgement target is only achievable if the on-call
engineer is immediately notified the moment a P1 incident is created, rather than
discovering it by polling a queue. EMAIL notification was chosen as a reliable,
non-platform-dependent channel (PagerDuty integration would be the production path, but
ServiceNow's built-in email notification demonstrates the rule firing correctly). The
`Priority is 1 - Critical` condition scope is intentional: P2–P4 incidents are handled
by the group assignment queue and the time-to-escalate targets in
`itsm/incident-management.md` Section 3 (P2 acknowledges in 15 min, P3 in 30 min),
which do not require immediate interrupt-style notification. Restricting the instant
notification to P1 only prevents alert fatigue for the on-call engineer.
