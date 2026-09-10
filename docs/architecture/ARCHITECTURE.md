# Return & Refund Platform — Architecture Overview

> Reflects the current implemented state of the project (backend, 3 microservices, frontend, CI/CD, and Kubernetes deployment). For CI/CD operational detail see `docs/devops/Jenkins_Operations_Runbook.md`. For the Jenkins rollout history see `docs/Jenkins_Implementation_Plan.md`.

## System Architecture

```mermaid
graph TB
    subgraph "Client"
        UI["React + Vite Frontend<br/>Nginx :80 (dev: Vite :5173)"]
    end

    subgraph "Reverse Proxy (Nginx, in frontend container)"
        Proxy["/api/returns, /api/analytics -> backend<br/>/api/notifications -> notification-service<br/>/api/audit-logs -> audit-service<br/>/api/feedback -> feedback-service"]
    end

    Backend["Spring Boot Backend :8080<br/>Return/Refund REST API"]
    NotifService["Notification Service :8081"]
    AuditService["Audit Service :8082"]
    FeedbackService["Feedback Service :8084"]
    Mongo[("MongoDB 7.0 :27017<br/>4 logical DBs, 1 instance")]

    UI --> Proxy
    Proxy --> Backend
    Proxy --> NotifService
    Proxy --> AuditService
    Proxy --> FeedbackService

    Backend -->|REST, best-effort, failures logged not thrown| NotifService
    Backend -->|REST, best-effort, failures logged not thrown| AuditService
    FeedbackService -->|REST, validates refund status| Backend

    Backend --> Mongo
    NotifService --> Mongo
    AuditService --> Mongo
    FeedbackService --> Mongo

    classDef svc fill:#f3e5f5,stroke:#4a148c,stroke-width:2px,color:#000
    classDef data fill:#e8f5e9,stroke:#1b5e20,stroke-width:2px,color:#000
    class Backend,NotifService,AuditService,FeedbackService svc
    class Mongo data
```

All inter-service calls use plain synchronous REST (`RestTemplate`/`WebClient`), not an event bus or message queue. `backend` calls `notification-service` and `audit-service` fire-and-forget style: failures are caught and logged, not propagated as request errors (see `NotificationServiceClient`/`AuditServiceClient`). `feedback-service` calls `backend` synchronously to verify a return's refund status before accepting feedback.

---

## Services

| Service | Port | Responsibility | Database |
|---|---:|---|---|
| `backend` | 8080 | Return/refund lifecycle: create, inspect, decide, disposition, refund callback; also serves an operations analytics endpoint | `return_refund_db` |
| `notification-service` | 8081 | Triggered notifications (email/SMS-style records) with templated messages | `notification_db` |
| `audit-service` | 8082 | Append-style audit log entries and summaries | `audit_db` |
| `feedback-service` | 8084 | Customer feedback tied to a completed refund; calls back into `backend` to validate refund status | `capsule_feedback` |
| `frontend` | 80 (Nginx) / 5173 (Vite dev) | React 19 + TypeScript SPA; role-based views (Customer, Inspector, Analyst, Operations) | — |
| `mongodb` | 27017 | Single MongoDB 7.0 instance, one logical database per service | — |

All four Java services are independent Spring Boot 3.3.4 / Java 17 Maven projects (Spring Web, Spring Data MongoDB, Validation, Actuator, springdoc-openapi). Each exposes `/actuator/health/liveness` and `/actuator/health/readiness`.

---

## Real API Surface (as implemented)

### Backend (`/api/returns`, `ReturnRequestController`)
- `POST /api/returns` — create a return request
- `GET /api/returns` / `GET /api/returns/{id}` — list / fetch
- `PUT /api/returns/{id}/status` — advance stage
- `POST /api/returns/{id}/inspection` — record inspection
- `POST /api/returns/{id}/decision` — refund approve/reject decision
- `POST /api/returns/{id}/refund-callback` — idempotent refund callback
- `GET /api/returns/{id}/audit-trail` — audit events for a return
- `GET /api/analytics/dashboard` — operations analytics (falls back to local computation if the optional analytics port is unavailable)

### Notification Service (`/api/notifications`)
- `POST /api/notifications/trigger` — send a templated notification
- `GET /api/notifications` / `GET /api/notifications/{id}`

### Audit Service (`/api/audit-logs`)
- `POST /api/audit-logs` — create an audit entry
- `GET /api/audit-logs` — query, with summary aggregation support

### Feedback Service (`/api/feedback`)
- `POST /api/feedback` — submit feedback (rejects if the linked return's refund isn't completed)
- `GET /api/feedback` / `GET /api/feedback/{id}`
- `GET /api/feedback/dashboard` — operations feedback dashboard

All services publish OpenAPI/Swagger UI via `springdoc-openapi-starter-webmvc-ui`.

---

## Deployment Topologies

### 1. Docker Compose (`docker-compose.yml`) — local all-in-one
Six containers on one bridge network (`capsule-net`): `mongodb`, `notification-service`, `audit-service`, `feedback-service`, `backend`, `frontend`. Frontend Nginx reverse-proxies `/api/*` to the other containers by Compose service name. Images tagged `:latest`; not used for CI-driven promotion.

### 2. Kubernetes on Kind (`k8s/`) — CI/CD-deployed target
- Cluster: `capsule-cluster` (single control-plane node), namespace `capsule`.
- NodePorts (mapped by `k8s/kind-config.yaml`): frontend `30080`, backend `30081`, notification `30082`, audit `30083`, feedback `30084`.
- `backend` and `frontend`: 2 replicas each; `audit-service`, `notification-service`, `feedback-service`: 1 replica each; `mongodb`: 1 replica.
- `backend` has an HPA (`backend-hpa.yaml`): min 2 / max 5 replicas, target 50% CPU.
- All 5 application Deployments currently pull immutable, commit-SHA-tagged images from a self-hosted **Nexus** Docker registry (see CI/CD section) via an `imagePullSecrets` reference (`nexus-registry-credentials`, provisioned directly with `kubectl`, not committed to source).
- Liveness/readiness probes: `backend`/`frontend` use standard timings; `audit-service`, `notification-service`, `feedback-service` use extended `initialDelaySeconds` (90s/60s) to tolerate slower JVM startup under constrained local-dev CPU.

---

## CI/CD Pipeline

Two CI systems, deliberately split in responsibility:

| System | Role | Trigger |
|---|---|---|
| **GitHub Actions** (`.github/workflows/ci.yml`) | Pull-request/merge test gate: backend unit + Mongo-backed integration tests, frontend test/lint/build. No image build or deploy. | Push/PR to `main` |
| **Jenkins** (`Jenkinsfile`, job `ci-cd-pipeline`, running in WSL Ubuntu) | Full pipeline: everything GitHub Actions does, plus building all 5 Docker images (tagged with commit SHA), pushing them to Nexus, and (manually, via `kubectl`) deploying to the Kind cluster. | Manual **Build Now** only — no webhook |

Pipeline stages: checkout & metadata → toolchain check → backend unit tests (4 modules) → backend integration tests (throwaway `mongo:7.0` container) → frontend validation (`npm ci`/`test`/`lint`/`build`) → Docker image build (all 5 services) → push to Nexus.

Registry: self-hosted **Nexus Repository OSS**, Docker hosted repo `capsule-docker` on `localhost:8092` (plain HTTP, registered as an insecure registry on both the Docker daemon and the Kind node's containerd).

Full operational detail (credentials, environment map, manual deployment steps, smoke tests, rollback, known environment deviations) is documented in `docs/devops/Jenkins_Operations_Runbook.md`.

---

## MongoDB Data Model (per service, one logical DB each)

- **`return_refund_db`** (`returns` collection): return request with embedded inspection, refund decision, and disposition sub-documents; `ReturnStage` state machine (e.g. `RECEIVED` → ... → refund states); idempotency on refund callbacks.
- **`notification_db`**: notification records with type, channel, status, and template used.
- **`audit_db`**: audit log entries keyed by entity/action/actor/timestamp.
- **`capsule_feedback`**: feedback tied to `returnId`, with rating/comment; write is rejected unless the backend confirms the refund is completed.

---

## Known Gaps / Deviations (kept accurate on purpose)

- No API gateway, service mesh, message queue, or Redis cache exist in this project — inter-service calls are direct synchronous REST.
- No authentication/authorization is implemented; role-based UI views are client-side only.
- `k8s/secrets/capsule-secret.yaml` contains plaintext MongoDB URIs and is **not** used as the CI/CD secret source — see the runbook.
- Jenkins is currently run with security disabled (single-developer local setup) — not suitable for shared use as-is.
- CI toolchain deviates slightly from originally documented versions: Java 21 (repo targets 17, compiles fine under `--release 17`), Node 22 on Jenkins (Node 20 is incompatible with the frontend's `jsdom`/`vitest` versions; GitHub Actions still uses Node 20).

---

## References
- [microservices.md](./microservices.md) — service-level detail
- [Jenkins_Operations_Runbook.md](../devops/Jenkins_Operations_Runbook.md) — CI/CD operations
- [Jenkins_Implementation_Plan.md](../Jenkins_Implementation_Plan.md) — implementation history and step-by-step evidence
- [docker-k8s-roadmap.md](../devops/docker-k8s-roadmap.md) — Docker/K8s roadmap
