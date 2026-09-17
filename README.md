# CAP-19 Return & Refund Platform

A centralized e-commerce after-sales platform for the return lifecycle: customer request, warehouse inspection, refund decision, inventory disposition, notifications, and audit logging.

---

## Problem

Disconnected after-sales tools create duplicate refunds, conflicting item statuses, and weak audit history. This platform provides one role-based workspace for customers, warehouse inspectors, refund analysts, and inventory operators.

---

## Features

- **Customer self-service** — submit a return, track lifecycle status, view in-app notifications, and rate a completed refund (1–5 stars plus optional comment). Order history in the UI is demo data; returns persist in MongoDB.
- **Warehouse inspection** — queue of received items; record condition (`GOOD`, `DAMAGED`, `MISSING_PARTS`) and disposition (`RESALE`, `REFURBISH`, `DISPOSE`).
- **Refund decisioning** — approve or reject inspected returns; simulated payment-gateway callback with idempotency to avoid duplicate payouts.
- **Operations analytics** — KPIs, ageing, refund-status mix, recovery by disposition, alerts, and feedback aggregates. Analytics are computed by the core API (no standalone analytics service).
- **Notifications** — lifecycle events recorded by the notification service. Delivery is simulated (email / SMS / in-app / push are not sent to real providers).
- **Audit trail** — append-only events in the core API and a centralized audit microservice.

**Lifecycle:** `REQUESTED` → `RECEIVED` → `INSPECTED` → `REFUND_APPROVED` → `REFUNDED`

---

## Architecture

```text
                    React SPA (Vite / Nginx)
         Customer · Inspector · Analyst · Operations
                              │
                    HTTP / REST (proxied)
                              │
              ┌───────────────┴────────────────┐
              ▼                                ▼
     Spring Boot API :8080           Feedback :8084
     (returns, inspection,           (post-refund ratings)
      decisions, local analytics)
              │
     ┌────────┼────────┐
     ▼        ▼        ▼
 Notify    Audit     MongoDB 7
 :8081     :8082     :27017
```

| Component | Stack | Port | Data |
|---|---|---|---|
| Frontend | React 19, TypeScript, Vite, Tailwind CSS, Recharts, React Router | 5173 (dev), 80 / 3000 (Docker) | — |
| Backend | Java 17, Spring Boot 3.3, Spring Data MongoDB, Actuator, SpringDoc | 8080 | `return_refund_db` |
| Notification service | Spring Boot 3.3 | 8081 | `notification_db` |
| Audit service | Spring Boot 3.3 | 8082 | `audit_db` |
| Feedback service | Spring Boot 3.3 | 8084 | `capsule_feedback` |
| Database | MongoDB 7 | 27017 | collections below |

CI runs on GitHub Actions (Java unit/integration tests, frontend lint/test/build). Kubernetes manifests live under `k8s/` (Kind cluster, Deployments, NodePort Services, ConfigMap, Secret, metrics-server, backend HPA).

---

## Repository layout

```text
.
├── frontend/               # React SPA
├── backend/                # Core return & refund API
├── notification-service/
├── audit-service/
├── feedback-service/
├── monitoring/             # Prometheus + Grafana provisioning
│   ├── prometheus/         # prometheus.yml, alerts.yml
│   └── grafana/            # dashboards, datasource, provider
├── k8s/                    # Kind + Kubernetes manifests
├── docs/                   # Requirements, architecture, testing
├── docker-compose.yml
└── .github/workflows/ci.yml
```

---

## Prerequisites

- Docker and Docker Compose (recommended), **or**
- Node.js 20+, JDK 17+, Maven 3.8+, MongoDB 7 on port `27017`

---

## Getting started

### Docker Compose (recommended)

```bash
docker compose up --build
```

| Service | URL |
|---|---|
| UI | http://localhost:3002 |
| Backend API | http://localhost:8090 |
| Swagger (backend) | http://localhost:8090/swagger-ui.html |
| Health | http://localhost:8090/actuator/health |
| Notification | http://localhost:8081 |
| Audit | http://localhost:8082 |
| Feedback | http://localhost:8084 |
| Prometheus | http://localhost:9091 |
| Grafana | http://localhost:3001 (admin/admin) |

Sign in by choosing a role. There is no real authentication.

### Local (without Docker)

1. Start MongoDB on `27017`.
2. In separate terminals:

```bash
cd notification-service && mvn spring-boot:run
cd audit-service && mvn spring-boot:run
cd backend && mvn spring-boot:run
cd feedback-service && mvn spring-boot:run
cd frontend && npm install && npm run dev
```

UI: http://localhost:5173 (Vite proxies `/api/*` to the services).

### Mock workflow smoke test

With MongoDB and all four application services running, execute:

```bash
node scripts/smoke-test.js
```

The script creates its own synthetic return and verifies receipt, inspection, refund approval, simulated payment callback, feedback submission, and final `REFUNDED` / `PAID` state. Set `BACKEND_URL` or `FEEDBACK_URL` when the services use non-default addresses.

### Validation status

On 2026-09-15, backend unit tests, audit-service tests, notification-service tests, feedback-service tests, frontend tests, and the frontend production build passed. The full Docker Compose startup and mock end-to-end journey require Docker and should be verified on a Docker-enabled machine; Docker was unavailable in the validation environment.

---

## API summary

Base URL: `http://localhost:8080`

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/returns` | Create a return request |
| `GET` | `/api/returns` | List return requests |
| `GET` | `/api/returns/{id}` | Get one return |
| `GET` | `/api/returns/{id}/events` | Core audit timeline |
| `PUT` | `/api/returns/{id}/status` | Update lifecycle stage |
| `GET` | `/api/returns/inspection-queue` | Inspector queue |
| `PUT` | `/api/returns/{id}/inspection` | Record condition and disposition |
| `GET` | `/api/returns/analyst/dashboard` | Pending refunds and reconciliation |
| `PUT` | `/api/returns/{id}/decision` | Approve or reject refund |
| `POST` | `/api/returns/{id}/refund-callback` | Simulated payment-gateway callback |
| `GET` | `/api/returns/operations/analytics` | Operations KPIs and charts |
| `DELETE` | `/api/returns/{id}` | Delete a return |

Supporting services:

| Service | Base path |
|---|---|
| Notifications | `http://localhost:8081/api/notifications` |
| Audit logs | `http://localhost:8082/api/audit-logs` |
| Feedback | `http://localhost:8084/api/feedback` |

Postman collection: `docs/testing/Return_Refund_Microservices.postman_collection.json`

---

## Data stores

| Database | Collections |
|---|---|
| `return_refund_db` | `return_requests`, `return_audit_events` |
| `audit_db` | `business_audit_logs` |
| `notification_db` | `notifications` |
| `capsule_feedback` | `customer_feedback` |

---

## Assumptions and limitations

- Role selection is client-side demo login (no SSO, OAuth, JWT, or Spring Security).
- Payment settlement and carrier tracking are simulated; there is no Stripe, PayPal, or shipping-provider integration.
- Notifications are stored and marked sent; they are not delivered to real channels.
- There is no Express middleware and no standalone analytics microservice.

---

## Documentation

- [Documentation index](docs/README.md)
- [Microservices](docs/architecture/microservices.md)
- [Docker and Kubernetes](docs/devops/docker-k8s-roadmap.md)
- [Docker Monitoring demo](docs/demo/demo-Docker-Monitoring.md)
- [SLO/SLI definitions & error budgets](docs/observability/SLO-SLI.md)
- [Testing](docs/testing/Testing.md)
- [Feedback integration](docs/integrations/FEEDBACK_SERVICE_INTEGRATION.md)
