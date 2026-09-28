# 🎯 ITSM + ServiceNow Implementation Demo

## CAP-19 Return/Refund Platform

---

## Project Overview

**CAP-19** is a microservices-based **return/refund management platform** for e-commerce. Five services handle returns: 
- **Backend** (core logic) → **Fraud-Risk** (ML scoring) → **Notification** (customer emails) → **Audit** (compliance logs) → **Feedback** (surveys)
- All backed by **MongoDB** and monitored via **Prometheus/Grafana**

**What we built:** Applied ITIL 4 best practices to manage this platform operationally — treating the *platform itself* as the IT service, not the customer-facing returns workflow.

---

## The Strategy

Built a complete **incident → problem → change** lifecycle:
- **Incident Management:** P1-P4 priority matrix, escalation matrix (L1 → L2 → L3), SLA targets
- **Problem Management:** Root-cause analysis (5 Whys) + Known Error Database (KEDB) 
- **Change Management:** Standard (auto-approved) vs. Normal (CAB review) vs. Emergency (hotfix) changes
- **ServiceNow Configuration:** 2 custom tables, 3 user tiers, 4 SLAs, 1 catalog item, 2 change types, 1 notification rule

---

## Platform Architecture

```mermaid
graph LR
    A["🔹 Backend<br/>Port 8080<br/>Core returns logic"]
    B["🔹 Fraud-Risk<br/>Port 8085<br/>Risk scoring"]
    C["🔹 Notification<br/>Port 8081<br/>Email delivery"]
    D["🔹 Audit<br/>Port 8082<br/>Compliance logs"]
    E["🔹 Feedback<br/>Port 8084<br/>Customer surveys"]
    F[("MongoDB<br/>Shared data")]

    A --> F
    B -.-> A
    C -.-> A
    D -.-> A
    E -.-> A

    style A fill:#1e40af,color:#ffffff,stroke:#60a5fa,stroke-width:2px
    style B fill:#854d0e,color:#ffffff,stroke:#facc15,stroke-width:2px
    style C fill:#6b21a8,color:#ffffff,stroke:#c084fc,stroke-width:2px
    style D fill:#115e59,color:#ffffff,stroke:#2dd4bf,stroke-width:2px
    style E fill:#831843,color:#ffffff,stroke:#f472b6,stroke-width:2px
    style F fill:#166534,color:#ffffff,stroke:#4ade80,stroke-width:2px
```

**Solid arrows** = core workflow (blocking) | **Dotted arrows** = graceful fallback (non-blocking)

---

## Priority Matrix (P1–P4)

| Priority | Scenario | Impact | Target |
|----------|----------|--------|--------|
| **P1** | Backend or MongoDB down | ⛔ No returns processable | 1 hour |
| **P2** | Fraud-risk or notification down | ⚠️ Reduced capability | 4 hours |
| **P3** | Performance degradation or audit-service down | 📊 Slow but usable | 8 hours |
| **P4** | Feedback service slow or cosmetic | 📝 Minor impact | 24 hours |

**Key:** P1 is truly critical because it blocks the entire return workflow. P2/P3 have fallbacks built in (fraud returns UNSCORED, notification is async).

---

## Incident Lifecycle

```mermaid
flowchart TD
    A["🔔 Detect"] 
    B["📝 Log"]
    C["🏷️ Categorize"]
    D["⚡ Prioritize"]
    E["🔍 Diagnose"]
    F["🔧 Resolve"]
    G["✅ Close"]

    A --> B --> C --> D --> E --> F --> G

    style A fill:#dc2626,color:#ffffff,stroke:#b91c1c,stroke-width:2px
    style B fill:#ea580c,color:#ffffff,stroke:#c2410c,stroke-width:2px
    style C fill:#d97706,color:#ffffff,stroke:#b45309,stroke-width:2px
    style D fill:#dc2626,color:#ffffff,stroke:#b91c1c,stroke-width:2px
    style E fill:#0d9488,color:#ffffff,stroke:#0f766e,stroke-width:2px
    style F fill:#0284c7,color:#ffffff,stroke:#0369a1,stroke-width:2px
    style G fill:#16a34a,color:#ffffff,stroke:#15803d,stroke-width:2px
```

**Example:** ServiceDown (14:03) → INC0042710 → MongoDB OOMKilled → restart (14:28) → resolved

---

## ServiceNow Configuration

### 1️⃣ Custom Tables

**u_return_request:** order_id, item_id, reason, amount, stage, risk_band  
**u_fraud_risk_score:** order_id, risk_score, risk_band, top_factors

### 2️⃣ Users, Groups & Roles

```mermaid
graph TD
    A["👤 L1<br/>l1.support<br/>Triage(Ticket routing)"]
    B["👤 L2<br/>l2.engineer<br/>Code fix"]
    C["👤 L3<br/>l3.architect<br/>CAB chair(Change Advisory Board)"]

    A -->|P1: 20m| B
    B -->|P1: 45m| C

    style A fill:#166534,color:#ffffff,stroke:#4ade80,stroke-width:2px
    style B fill:#1e40af,color:#ffffff,stroke:#60a5fa,stroke-width:2px
    style C fill:#854d0e,color:#ffffff,stroke:#facc15,stroke-width:2px
```

Escalation targets: L1 acknowledges (5 min) → escalates to L2 if not resolved (20 min) → L3 if still stuck (45 min)

---

### 3️⃣ SLA Definitions

```mermaid
graph TB
    P1["P1 | 1h | ServiceDown"]
    P2["P2 | 4h | Fraud-risk down"]
    P3["P3 | 8h | High latency"]
    P4["P4 | 24h | Minor issues"]

    style P1 fill:#dc2626,color:#ffffff,stroke:#b91c1c,stroke-width:2px
    style P2 fill:#ea580c,color:#ffffff,stroke:#c2410c,stroke-width:2px
    style P3 fill:#d97706,color:#ffffff,stroke:#b45309,stroke-width:2px
    style P4 fill:#16a34a,color:#ffffff,stroke:#15803d,stroke-width:2px
```

### 4️⃣ Catalog Item

**Request Manual Refund Review:** Order ID, Reason, Amount, Risk Band  
Used when analyst needs to escalate a HIGH-risk return for manual decision.

### 5️⃣ Change Management

**Standard Change** (auto-approved):
```mermaid
graph LR
    A["RFC"] --> B["✅ Auto"] --> C["🚀 Deploy"]

    style A fill:#ea580c,color:#ffffff,stroke:#c2410c,stroke-width:2px
    style B fill:#16a34a,color:#ffffff,stroke:#15803d,stroke-width:2px
    style C fill:#0284c7,color:#ffffff,stroke:#0369a1,stroke-width:2px
```

**Normal Change** (CAB review required):
```mermaid
graph LR
    A["RFC"] --> B["⏳ CAB"] --> C["✏️ Approve"] --> D["🚀 Deploy"]

    style A fill:#ea580c,color:#ffffff,stroke:#c2410c,stroke-width:2px
    style B fill:#dc2626,color:#ffffff,stroke:#b91c1c,stroke-width:2px
    style C fill:#0d9488,color:#ffffff,stroke:#0f766e,stroke-width:2px
    style D fill:#0284c7,color:#ffffff,stroke:#0369a1,stroke-width:2px
```

### 6️⃣ Notification Rule

P1 incident created → Email sent to Returns L1 Support → Team paged immediately

---

## Problem Management Example

### MongoDB Connection Pool Exhaustion

```mermaid
graph TD
    A["🔔 Alert fires 3x<br/>INC0042710, INC0043021<br/>INC0043187"]
    B["🤔 Pattern detected"]
    C["📋 Create Problem<br/>PRB-00041"]
    D["🔍 Root cause found<br/>Connection pool exhaustion"]
    E["📚 Known Error<br/>KEDB-00041"]
    F["🔧 Workaround<br/>Restart pods"]
    G["✅ Permanent fix<br/>Indexes + pagination"]

    A --> B --> C --> D --> E
    E --> F
    E --> G

    style A fill:#dc2626,color:#ffffff,stroke:#b91c1c,stroke-width:2px
    style B fill:#4b5563,color:#ffffff,stroke:#374151,stroke-width:2px
    style C fill:#ea580c,color:#ffffff,stroke:#c2410c,stroke-width:2px
    style D fill:#4b5563,color:#ffffff,stroke:#374151,stroke-width:2px
    style E fill:#0d9488,color:#ffffff,stroke:#0f766e,stroke-width:2px
    style F fill:#0284c7,color:#ffffff,stroke:#0369a1,stroke-width:2px
    style G fill:#16a34a,color:#ffffff,stroke:#15803d,stroke-width:2px
```

**Key insight:** Recurring alerts → Problem record → Known Error with documented workaround. Don't treat every alert as a fresh incident.

---

## SRE SLOs → ITIL SLAs Integration

```mermaid
graph LR
    A["📊 SRE SLOs<br/>Backend: 99.5%"]
    B["🔀 ServiceNow SLAs<br/>P1: 1h, P2: 4h"]
    C["🚨 Prometheus alerts<br/>ErrorBudgetFastBurn"]
    D["🎯 Incident escalation"]

    A --> B --> C --> D

    style A fill:#1e40af,color:#ffffff,stroke:#60a5fa,stroke-width:2px
    style B fill:#4338ca,color:#ffffff,stroke:#818cf8,stroke-width:2px
    style C fill:#dc2626,color:#ffffff,stroke:#ef4444,stroke-width:2px
    style D fill:#ea580c,color:#ffffff,stroke:#f97316,stroke-width:2px
```

**Loop:** SLO breach → Prometheus alert → ServiceNow incident → L1 paged → SLA timer starts

---

## Live Demo Flow

**Step 1:** Show the 5 services — "These microservices are managed end-to-end"

**Step 2:** Create a mock P1 incident → ServiceNow auto-calculates 1-hour SLA timer → show escalation to L2 at 20 min

**Step 3:** Show a Normal change record with CAB approvers → "Standard changes auto-approve, Normal changes need CAB review"

**Step 4:** Show Problem PRB-00041 & Known Error KEDB-00041 → "Recurring alerts become Problems with documented workarounds"

**Step 5:** Point to SLO→SLA integration → "Real SLOs become SLA targets, guarded by Prometheus alerts"

---

## Key Takeaways

✅ **ITSM is structured operational discipline** — not just theory, but incident → problem → change lifecycle with clear ownership

✅ **Graceful degradation prevents false P1s** — fraud-risk down ≠ P1 because it returns UNSCORED and customers still get refunds

✅ **Recurring alerts become Problems** — PRB-00041 + KEDB-00041 prevent treating the same MongoDB issue as 3 separate incidents

✅ **Escalation has teeth** — L1 → L2 at 20 min (P1), L2 → L3 at 45 min. SLA timers enforce accountability at each tier

✅ **SLOs drive SLAs drive incidents** — Prometheus guards the 99.5% SLO, ServiceNow enforces the 1-hour P1 SLA

---

**📊 ITSM + ServiceNow Demo Presentation | CAP-19 Return/Refund Platform**
