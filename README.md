# CAP-19 Return & Refund Platform

A centralized e-commerce after-sales platform for managing the complete return and refund lifecycle: customer return requests, warehouse inspection, refund decisioning, inventory disposition, simulated notifications, centralized audit trails, post-refund customer feedback, and full-stack observability.

---

## Problem

Disconnected after-sales tools create duplicate refunds, conflicting item statuses, manual operational overhead, and weak audit history. This platform provides a single role-based workspace uniting customers, warehouse inspectors, refund analysts, and operations managers around a single source of truth.

---

## Features

- **Customer self-service** — submit return requests, track real-time lifecycle status, review in-app notification alerts, and submit a 1–5 star rating with optional feedback comments upon refund completion.
- **Warehouse inspection** — triage received items in a dedicated inspection queue; record condition (`GOOD`, `DAMAGED`, `MISSING_PARTS`) and assign inventory disposition (`RESALE`, `REFURBISH`, `DISPOSE`).
- **Refund decisioning & payout** — approve or reject inspected returns with amount validation; includes simulated payment-gateway webhook callbacks with idempotency checks to prevent duplicate payouts.
- **Post-refund customer feedback** — dedicated microservice allowing customers to rate completed refunds (`stage=REFUNDED`, `refundStatus=PAID`); enforces one feedback submission per return request with duplicate prevention.
- **Operations analytics** — unified KPI dashboard tracking volume, ageing, return stage distribution, inventory recovery value, and aggregated CSAT rating metrics.
- **Simulated notifications** — multi-channel notification events (email, SMS, in-app, push) captured and persisted across every lifecycle stage transition.
- **Centralized audit trail** — immutable, append-only compliance event logging captured by both the core domain service and a dedicated audit microservice.

**Return Lifecycle Stages:**
```text
REQUESTED ──► RECEIVED ──► INSPECTED ──► REFUND_APPROVED ──► REFUNDED
                                 │
                                 └──► REJECTED (terminal)
```

---

## Architecture

The platform runs as a microservices architecture composed of four Spring Boot services, a React frontend served via Nginx in containers, a multi-tenant MongoDB 7 instance, and a Dockerized Prometheus + Grafana observability layer.

```text
                         ┌────────────────────────────────────────────────────────┐
                         │                 React Frontend (SPA)                   │
                         │      Customer · Inspector · Analyst · Operations       │
                         │           Port: 3002 (Docker) / 5173 (Dev)             │
                         └───────────────────────────┬────────────────────────────┘
                                                     │ HTTP / REST
                                    ┌────────────────┴────────────────┐
                                    │                                 │
                                    ▼                                 ▼
                    ┌───────────────────────────────┐ ┌───────────────────────────────┐
                    │       Core Backend API        │ │       Feedback Service        │
                    │ Returns, Inspection, Decision │◄┼─(Validates refund completed)──┤
                    │   Port: 8090 / 8080 (Local)   │ │          Port: 8084           │
                    └───────┬───────────────┬───────┘ └───────────────┬───────────────┘
                            │ HTTP POST     │ HTTP POST               │
                            ▼               ▼                         │
            ┌─────────────────────────┐   ┌─────────────────────────┐ │
            │  Notification Service   │   │      Audit Service      │ │
            │ Simulated Multi-Channel │   │ Central Compliance Log  │ │
            │       Port: 8081        │   │       Port: 8082        │ │
            └───────────────┬─────────┘   └───────────┬─────────────┘ │
                            │                         │               │
                            ▼                         ▼               ▼
   ═══════════════════════════════════════════════════════════════════════════════════════════════════
                                          PERSISTENCE LAYER
                                MongoDB Community Edition 7.0 (:27017)
                [ return_refund_db ]  [ notification_db ]  [ audit_db ]  [ capsule_feedback ]
   ═══════════════════════════════════════════════════════════════════════════════════════════════════
                                                   :
                                                   : scrapes /actuator/prometheus (15s)
                                                   ▼
   ────────────────────────────────────── OBSERVABILITY LAYER ────────────────────────────────────────
       ┌──────────────────────────────────────────────┐        ┌────────────────────────────────────┐
       │             Prometheus (:9091)               │ PromQL │          Grafana (:3001)           │
       │ Scrapes Backend, Notify, Audit, and Feedback ├───────►│  5 Golden-Signal & SLI Dashboards  │
       │ Evaluates 28 Service & Error Budget Alerts   │        │  30-Day Error Budget Remaining     │
       └──────────────────────────────────────────────┘        └────────────────────────────────────┘
   ───────────────────────────────────────────────────────────────────────────────────────────────────
```

### Component Breakdown

| Component | Technology | Docker Port | Local Port | Data Store |
|---|---|---|---|---|
| **Frontend** | React 19, TypeScript, Vite, Tailwind CSS | `3002:80` | `5173` | — |
| **Backend API** | Java 17, Spring Boot 3.3, Spring Data MongoDB | `8090:8080` | `8080` | `return_refund_db` |
| **Notification Service** | Java 17, Spring Boot 3.3, Spring Data MongoDB | `8081:8081` | `8081` | `notification_db` |
| **Audit Service** | Java 17, Spring Boot 3.3, Spring Data MongoDB | `8082:8082` | `8082` | `audit_db` |
| **Feedback Service** | Java 17, Spring Boot 3.3, Spring Data MongoDB | `8084:8084` | `8084` | `capsule_feedback` |
| **MongoDB** | MongoDB Community 7.0 | `27017:27017` | `27017` | All 4 databases |
| **Prometheus** | Prometheus 2.x (`prom/prometheus`) | `9091:9090` | — | Scrape target storage |
| **Grafana** | Grafana 10+ (`grafana/grafana`) | `3001:3000` | — | Provisioned dashboards |

> **Port Remapping Note:** In Docker Compose, Frontend (`3002`), Backend (`8090`), Prometheus (`9091`), and Grafana (`3001`) use remapped host ports to avoid conflicts with common local services. Internal service-to-service communication on `capsule-net` uses standard ports (e.g. `backend:8080`, `mongodb:27017`).

---

## Repository Layout

```text
.
├── frontend/                     # React SPA (TypeScript, Vite, Tailwind CSS, Recharts)
├── backend/                      # Core return & refund domain API (Spring Boot 3.3)
├── notification-service/         # Event notification microservice (Spring Boot 3.3)
├── audit-service/                # Central compliance audit log microservice (Spring Boot 3.3)
├── feedback-service/             # Post-refund CSAT rating microservice (Spring Boot 3.3)
├── monitoring/                   # Observability provisioning configuration
│   ├── prometheus/               # prometheus.yml (scrape configs), alerts.yml (28 alerting rules)
│   └── grafana/                  # Provisioning configuration and dashboard JSONs
│       ├── provisioning/         # Datasource and dashboard provider YAMLs
│       └── dashboards/           # 5 provisioned golden-signal dashboards
├── k8s/                          # Kubernetes manifests for Kind cluster (Deployments, Services, HPA)
├── ansible/                      # Automation playbooks for deployment, preflight, smoke test, rollback
├── docs/                         # Authoritative documentation tree
│   ├── architecture/             # System and microservices architecture
│   ├── demo/                     # Guided demo walkthrough scripts and slide decks
│   ├── devops/                   # Docker, K8s, Jenkins, and Ansible implementation guides
│   ├── integrations/             # Service integration contracts (e.g. feedback-service)
│   ├── observability/            # SLO/SLI definitions, error budgets, PromQL formulas
│   ├── reports/                  # Assessment and code quality audit reports
│   ├── requirements/             # BRD, FRD, and User Stories
│   ├── roadmap/                  # Implementation milestones
│   └── standards/                # Code formatting, comments, naming conventions, exception handling
├── scripts/                      # Automated smoke tests (E2E lifecycle validation)
├── docker-compose.yml            # Multi-container orchestration (8 services + monitoring)
└── .github/workflows/ci.yml      # GitHub Actions CI pipeline (test & build verification)
```

---

## Tech Stack

| Technology | Category | Where Used | Purpose |
|---|---|---|---|
| **Java 17 / Spring Boot 3.3.4** | Backend Services | `backend/`, `notification-service/`, `audit-service/`, `feedback-service/` | REST microservices runtime, Spring Data MongoDB, Micrometer metrics, Actuator health |
| **MongoDB 7.0** | Database | Docker Compose, Kind Kubernetes, Local | Multi-tenant persistent document store for all 4 microservices |
| **React 19 / TypeScript** | Frontend | `frontend/` | Role-based SPA (Customer, Inspector, Analyst, Operations) |
| **Vite / Tailwind CSS** | Frontend Tooling | `frontend/` | Fast HMR dev server, optimized production bundle, utility-first CSS |
| **Docker & Docker Compose** | Containerization | `docker-compose.yml`, 5 `Dockerfile`s | Local development stack, multi-stage builds (Maven JRE / Vite Nginx), shared bridge network |
| **Kubernetes (Kind)** | Orchestration | `k8s/` | Declarative container orchestration, NodePort services (`30080`–`30084`), ConfigMaps, Secrets, metrics-server, Backend HPA |
| **Ansible** | Infrastructure Automation | `ansible/` | Automated preflight environment checks, image deployment, health verification, and rollback playbooks |
| **Jenkins** | CI/CD Pipeline | `Jenkinsfile`, Docker agent | Automated pipeline for unit/integration testing, multi-stage Docker builds, and Nexus image registry publishing |
| **Prometheus** | Metrics & Alerting | `monitoring/prometheus/` (Docker Compose) | Pull-based metrics scraper (15s interval) and alerting engine evaluating 28 service rules |
| **Grafana** | Visualization | `monitoring/grafana/` (Docker Compose) | Provisioned golden-signal dashboards, custom SLI visualization, and 30-day error budget tracking |

---

## Prerequisites

- **Docker and Docker Compose** (recommended for full stack): Docker Engine 24+ / Docker Desktop with Compose v2.
- **For Local Development (without Docker):**
  - Node.js 20+ and npm 10+
  - OpenJDK 17+
  - Apache Maven 3.8+
  - MongoDB Community Edition 7.0 listening on `localhost:27017`

---

## Getting Started

### 1. Docker Compose (Recommended)

Bring up all 8 containers (4 Java services, frontend, MongoDB, Prometheus, Grafana) with a single command:

```bash
docker compose up --build -d
```

#### Verify Startup

Check that all containers report healthy status:

```bash
docker compose ps
```

#### Access Points

| Service | Host URL | Description / Credentials |
|---|---|---|
| **Web UI** | [http://localhost:3002](http://localhost:3002) | Role-based portal (Customer, Inspector, Analyst, Operations) |
| **Backend API** | [http://localhost:8090](http://localhost:8090) | Core return & refund REST API |
| **Swagger UI (Backend)** | [http://localhost:8090/swagger-ui.html](http://localhost:8090/swagger-ui.html) | OpenAPI documentation and interactive endpoint testing |
| **Notification Service** | [http://localhost:8081](http://localhost:8081) | Notification ingestion and status querying |
| **Audit Service** | [http://localhost:8082](http://localhost:8082) | Central audit logging API |
| **Feedback Service** | [http://localhost:8084](http://localhost:8084) | Customer feedback rating API |
| **Prometheus** | [http://localhost:9091](http://localhost:9091) | Metrics browser, target health, and alert rules |
| **Grafana** | [http://localhost:3001](http://localhost:3001) | Dashboards (**Username:** `admin` / **Password:** `admin`) |

#### Health Check Verification

Verify that all microservice health probes and metrics endpoints are operational:

```bash
curl -s http://localhost:8090/actuator/health
curl -s http://localhost:8081/actuator/health
curl -s http://localhost:8082/actuator/health
curl -s http://localhost:8084/actuator/health
```

---

### 2. Local Development (Without Docker)

1. Ensure MongoDB 7 is running locally on port `27017`.
2. Start the four Java microservices in separate terminal windows:

```bash
# Terminal 1: Notification Service
cd notification-service && mvn spring-boot:run

# Terminal 2: Audit Service
cd audit-service && mvn spring-boot:run

# Terminal 3: Core Backend API
cd backend && mvn spring-boot:run

# Terminal 4: Feedback Service
cd feedback-service && mvn spring-boot:run
```

3. Start the frontend development server:

```bash
# Terminal 5: Frontend
cd frontend
npm install
npm run dev
```

Open [http://localhost:5173](http://localhost:5173). The Vite development server automatically proxies `/api/*` calls to the respective backend services (`localhost:8080` and `localhost:8084`).

---

### 3. End-to-End Workflow Smoke Test

Validate the full end-to-end return lifecycle and drive metrics through the system:

```bash
# Against Docker Compose (remapped backend port 8090):
BACKEND_URL=http://localhost:8090 FEEDBACK_URL=http://localhost:8084 node scripts/smoke-test.js

# Against Local Dev (default backend port 8080):
node scripts/smoke-test.js
```

The script exercises the complete state machine:
1. Creates a synthetic return request (`REQUESTED`)
2. Transitions item to warehouse received (`RECEIVED`)
3. Submits inspection result: condition `GOOD`, disposition `RESALE` (`INSPECTED`)
4. Approves refund decision (`REFUND_APPROVED`)
5. Dispatches simulated payment callback with transaction ID (`REFUNDED` / `PAID`)
6. Submits 5-star customer feedback rating with comment via `feedback-service`
7. Verifies audit trail events across both backend and `audit-service`

---

## Observability

The platform includes a pre-configured observability stack powered by Micrometer, Prometheus, and Grafana.

### What is Monitored
- **Four Golden Signals per Service:** Latency (p50, p95, p99 via histogram quantiles), Traffic (requests/sec by route), Errors (5xx HTTP error ratio %), and Saturation (JVM heap utilization % and process CPU %).
- **Custom Business SLIs:**
  - `capsule_refunds_processed_total` (tracked by outcome: `success` / `failure`)
  - `capsule_refund_processing_duration_seconds` (timer for payment processing)
  - `capsule_return_requests_total` (counter partitioned by lifecycle stage)
  - `capsule_notifications_sent_total` (counter partitioned by channel and status)
  - `capsule_audit_events_written_total` (counter partitioned by event type)
  - `capsule_feedback_submitted_total` (counter partitioned by rating bucket: `1-2`, `3`, `4-5`)
- **Error Budget & Burn Rate:** Real-time 30-day availability error budget tracking (`Error Budget = 1 - SLO Target`).

### Provisioned Grafana Dashboards
Navigate to **Dashboards → Capsule** in Grafana ([http://localhost:3001](http://localhost:3001)):
1. **Capsule Service Overview:** Platform-wide health overview, active scrape targets, aggregate traffic, and error ratios.
2. **Capsule Backend Service:** Golden signals, custom refund SLIs, and an **Error Budget Remaining** gauge panel.
3. **Capsule Notification Service:** Golden signals and notification dispatch rates by channel.
4. **Capsule Audit Service:** Golden signals and immutable audit write throughput.
5. **Capsule Feedback Service:** Golden signals and customer CSAT rating distributions.

### Prometheus Alerting Rules
Prometheus ([http://localhost:9091/alerts](http://localhost:9091/alerts)) evaluates 28 production-grade rules (7 per service group):
- `ServiceDown` (critical): Service probe `up == 0` for 1 minute.
- `HighErrorRate` (warning/critical): 5xx error ratio > 5% (warning) or > 15% (critical) over 5 minutes.
- `HighLatency` (warning): p95 latency exceeds SLO target for 5 minutes.
- `ErrorBudgetFastBurn` (critical): Error budget burn rate > 14× over 5 minutes (consuming 30-day budget in ~2 days).
- `ErrorBudgetSlowBurn` (warning): Error budget burn rate > 3× over 1 hour.
- `HighMemorySaturation` (warning): JVM heap memory usage > 85% for 10 minutes.

📖 **Detailed References:**
- [SLO/SLI Definitions & Error Budgets](docs/observability/SLO-SLI.md) — Exact PromQL queries, SLO targets, mathematical derivations, and burn rate worked examples.
- [Docker Monitoring Demo Guide](docs/demo/demo-Docker-Monitoring.md) — Complete walkthrough for live demonstrations, including triggering alerts via container stops.

---

## API Summary

### Core Backend API (`/api/returns`) — Base: `http://localhost:8090` (Compose) / `http://localhost:8080` (Local)

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/returns` | Submit a new customer return request |
| `GET` | `/api/returns` | List all return requests |
| `GET` | `/api/returns/{id}` | Retrieve return details by ID |
| `GET` | `/api/returns/{id}/events` | Retrieve lifecycle audit event timeline |
| `PUT` | `/api/returns/{id}/status` | Update return lifecycle stage |
| `GET` | `/api/returns/inspection-queue` | List pending items in warehouse inspection queue |
| `PUT` | `/api/returns/{id}/inspection` | Record item condition and inventory disposition |
| `GET` | `/api/returns/analyst/dashboard` | Retrieve analyst queue (inspected returns, pending refunds) |
| `PUT` | `/api/returns/{id}/decision` | Submit refund approval or rejection decision |
| `POST` | `/api/returns/{id}/refund-callback` | Process simulated payment gateway callback (idempotent) |
| `GET` | `/api/returns/operations/analytics` | Retrieve aggregated operations KPIs, ageing, and breakdown charts |
| `DELETE` | `/api/returns/{id}` | Delete a return request |

### Supporting Microservices

| Service | Base URL | Key Endpoints | Description |
|---|---|---|---|
| **Notification Service** | `http://localhost:8081` | `POST /api/notifications/trigger`<br/>`GET /api/notifications`<br/>`GET /api/notifications/return/{id}`<br/>`PUT /api/notifications/{id}/read` | Ingests and simulates multi-channel notifications; tracks read status |
| **Audit Service** | `http://localhost:8082` | `POST /api/audit-logs`<br/>`GET /api/audit-logs`<br/>`GET /api/audit-logs/return/{id}`<br/>`GET /api/audit-logs/summary` | Append-only central audit logging and compliance summary queries |
| **Feedback Service** | `http://localhost:8084` | `POST /api/feedback`<br/>`GET /api/feedback/return/{returnRequestId}`<br/>`GET /api/feedback/operations/dashboard`<br/>`DELETE /api/feedback/{id}` | Validates refund completion, records CSAT 1–5 star ratings, generates metrics |

Interactive OpenAPI specifications are available at `/swagger-ui.html` on each respective service. Postman collection: [`docs/testing/Return_Refund_Microservices.postman_collection.json`](docs/testing/Return_Refund_Microservices.postman_collection.json).

---

## Data Stores

MongoDB 7.0 serves as the isolated persistent data store across all services:

| Database Name | Collection Name | Service Owner | Description |
|---|---|---|---|
| `return_refund_db` | `return_requests` | Backend API | Core return request documents, stages, amounts, inspection details |
| `return_refund_db` | `return_audit_events` | Backend API | Local domain audit event timeline for each return |
| `notification_db` | `notifications` | Notification Service | Simulated notification dispatches, recipients, channels, and delivery status |
| `audit_db` | `business_audit_logs` | Audit Service | Central immutable compliance logs for cross-cutting business events |
| `capsule_feedback` | `customer_feedback` | Feedback Service | Customer satisfaction ratings (1–5 stars), comments, and timestamps |

---

## CI/CD & Infrastructure

The project includes production-grade DevOps automation spanning CI gating, container image publishing, and orchestrator deployment:

- **GitHub Actions (`.github/workflows/ci.yml`):** Pull request validation gate. Compiles Java services, executes unit/integration tests with Maven, lints TypeScript, runs Vitest tests, and verifies the frontend production build.
- **Jenkins Pipeline (`Jenkinsfile`):** Continuous integration and publishing pipeline running on `main`. Executes full test suites, builds multi-stage Docker images, and pushes versioned images to a hosted Sonatype Nexus registry (`capsule-docker`). See [Jenkins Implementation Plan](docs/devops/Jenkins_Implementation_Plan.md) and [Jenkins Operations Runbook](docs/devops/Jenkins_Operations_Runbook.md).
- **Kubernetes / Kind (`k8s/`):** Declarative orchestration manifests for deploying the full microservices topology to a local Kind cluster. Includes multi-replica Deployments, NodePort Services (`30080`–`30084`), ConfigMaps, Secrets, `metrics-server` integration, and Horizontal Pod Autoscalers (HPA) for the backend. See [Docker & K8s Implementation Guide](docs/devops/docker-k8s-Implementation_Final.md).
- **Ansible Automation (`ansible/`):** Repeatable playbooks for preflight environment validation, automated Kubernetes deployments using versioned image tags, smoke test execution, and one-command rollback capabilities. See [Ansible Implementation Guide](docs/devops/Ansible_Implementation_Final.md) and [Ansible README](ansible/README.md).

---

## Assumptions and Limitations

- **Authentication:** Role selection is handled via a client-side role picker for demonstration purposes; there is no SSO, OAuth2/OIDC, JWT validation, or Spring Security layer enabled.
- **Payment & Carrier Simulation:** Payment gateway interactions (callbacks, transaction IDs, refunds) and carrier shipping events are simulated; no live integrations with Stripe, PayPal, FedEx, or UPS exist.
- **Simulated Notifications:** Notifications are stored and flagged as sent within MongoDB; no live outbound integration with SMTP, Twilio, or FCM is configured.
- **Alert Dispatch:** Prometheus alerting rules are active and evaluated in Prometheus (`http://localhost:9091/alerts`), but Alertmanager is not provisioned in the Compose stack; alerts do not dispatch external webhooks or emails.
- **Microservices Direct Routing:** There is no standalone API gateway (e.g. Spring Cloud Gateway) or Express proxy in the containerized deployment; the React frontend connects directly to service endpoints via Nginx proxy directives.

---

## Documentation Index

An authoritative guide to all documentation in the [`docs/`](docs/) directory:

| Document | Category | Description |
|---|---|---|
| [docs/README.md](docs/README.md) | Overview | Historical documentation hub and original platform notes |
| [docs/PROJECT_IMPROVEMENT_PLAN.md](docs/PROJECT_IMPROVEMENT_PLAN.md) | Tracking | Comprehensive engineering improvement plan and validation tracking record |
| [docs/ProjectStructure.md](docs/ProjectStructure.md) | Architecture | Repository structure layout and file categorization |
| [docs/ProjectStructureAudit.md](docs/ProjectStructureAudit.md) | Architecture | Audit record of repository naming and file hygiene |
| [docs/Learning/Learning-Guide.md](docs/Learning/Learning-Guide.md) | Onboarding | Learning guide covering core microservices and DevOps concepts |
| **Architecture & Integrations** | | |
| [docs/architecture/ARCHITECTURE.md](docs/architecture/ARCHITECTURE.md) | Architecture | Detailed system architecture, data models, and component flow |
| [docs/architecture/microservices.md](docs/architecture/microservices.md) | Architecture | Microservices decomposition rationale and service responsibilities |
| [docs/integrations/FEEDBACK_SERVICE_INTEGRATION.md](docs/integrations/FEEDBACK_SERVICE_INTEGRATION.md) | Integration | Contract definition and workflow for post-refund feedback integration |
| **Observability** | | |
| [docs/observability/SLO-SLI.md](docs/observability/SLO-SLI.md) | Observability | SLO/SLI targets, PromQL formulas, error budgets, and health triad definition |
| **DevOps & Infrastructure** | | |
| [docs/devops/docker-k8s-Implementation_Final.md](docs/devops/docker-k8s-Implementation_Final.md) | DevOps | Docker containerization and Kind Kubernetes implementation report |
| [docs/devops/Jenkins_Implementation_Plan.md](docs/devops/Jenkins_Implementation_Plan.md) | DevOps | Jenkins CI/CD pipeline architecture and Nexus registry design |
| [docs/devops/Jenkins_Operations_Runbook.md](docs/devops/Jenkins_Operations_Runbook.md) | DevOps | Operational runbook for maintaining and triggering Jenkins pipelines |
| [docs/devops/Ansible_Implementation_Plan.md](docs/devops/Ansible_Implementation_Plan.md) | DevOps | Ansible orchestration architecture and playbook design specification |
| [docs/devops/Ansible_Implementation_Final.md](docs/devops/Ansible_Implementation_Final.md) | DevOps | Final Ansible implementation, playbook verification, and rollback testing |
| [docs/devops/Grafana_Implementation_Plan.md](docs/devops/Grafana_Implementation_Plan.md) | DevOps | Monitoring stack and dashboard layout design specifications |
| [docs/devops/Grafana_Implementation_Final.md](docs/devops/Grafana_Implementation_Final.md) | DevOps | Final Grafana dashboard implementation and verification report |
| **Demos & Walkthroughs** | | |
| [docs/demo/demo-Docker-Monitoring.md](docs/demo/demo-Docker-Monitoring.md) | Demo | Step-by-step walkthrough for Docker monitoring, dashboards, and live alert testing |
| [docs/demo/demo-Docker-Kubernetes-Ansible.md](docs/demo/demo-Docker-Kubernetes-Ansible.md) | Demo | End-to-end demo guide for Docker packaging, K8s manifests, and Ansible deployments |
| [docs/demo/demo-Microservices.md](docs/demo/demo-Microservices.md) | Demo | Walkthrough of the decoupled microservices architecture |
| [docs/demo/demo-NodeJS.md](docs/demo/demo-NodeJS.md) | Demo | Historical demo script for frontend and scripting utilities |
| [docs/demo/demo-html-css-framework.md](docs/demo/demo-html-css-framework.md) | Demo | Frontend layout, design system, and component architecture demo |
| [docs/demo/demo-java.md](docs/demo/demo-java.md) | Demo | Spring Boot backend services and business logic presentation notes |
| [docs/demo/demo-javascript.md](docs/demo/demo-javascript.md) | Demo | Client-side state handling and TypeScript logic walkthrough |
| [docs/demo/demo-database-integration.pptx](docs/demo/demo-database-integration.pptx) | Presentation | Slide deck detailing MongoDB schema design and persistence layer |
| **Requirements & Roadmap** | | |
| [docs/requirements/BRD.md](docs/requirements/BRD.md) | Requirements | Business Requirements Document for after-sales returns management |
| [docs/requirements/FRD.md](docs/requirements/FRD.md) | Requirements | Functional Requirements Document detailing feature specs and validations |
| [docs/requirements/user-stories.md](docs/requirements/user-stories.md) | Requirements | User stories across Customer, Inspector, Analyst, and Ops personas |
| [docs/roadmap/IMPLEMENTATION_ROADMAP.md](docs/roadmap/IMPLEMENTATION_ROADMAP.md) | Roadmap | Phased implementation milestones from MVP to containerized microservices |
| **Engineering Standards** | | |
| [docs/standards/CodeFormatting.md](docs/standards/CodeFormatting.md) | Standards | EditorConfig, indentation, character encoding, and style rules |
| [docs/standards/CodeComments.md](docs/standards/CodeComments.md) | Standards | Code documentation standards and non-obvious rationale commenting |
| [docs/standards/NamingConventions.md](docs/standards/NamingConventions.md) | Standards | Identifier naming standards across Java, TypeScript, and JSON contracts |
| [docs/standards/ExceptionHandling.md](docs/standards/ExceptionHandling.md) | Standards | Standardized error handling, HTTP status codes, and non-breaking metrics guidelines |
| [docs/standards/ProjectCodeQualityPlan.md](docs/standards/ProjectCodeQualityPlan.md) | Standards | Quality gates, static analysis, test coverage thresholds, and review checklists |
| **Testing** | | |
| [docs/testing/Testing.md](docs/testing/Testing.md) | Testing | Comprehensive testing guide covering unit, integration, MockMvc, and Vitest suites |
| [docs/testing/Return_Refund_Microservices.postman_collection.json](docs/testing/Return_Refund_Microservices.postman_collection.json) | Testing | Postman API collection covering all 4 microservices |
| **Reports** | | |
| [docs/reports/PROJECT_ASSESSMENT_REPORT.md](docs/reports/PROJECT_ASSESSMENT_REPORT.md) | Reports | Technical assessment evaluating architecture, test coverage, and reliability |
| [docs/reports/InternshipCodeQualityReport.md](docs/reports/InternshipCodeQualityReport.md) | Reports | Comprehensive internship code quality review and audit summary |

