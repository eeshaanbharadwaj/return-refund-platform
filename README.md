# CAP-19 Return & Refund Platform

A centralized e-commerce after-sales platform for managing the complete return and refund lifecycle: customer return requests, warehouse inspection, refund decisioning, inventory disposition, simulated notifications, centralized audit trails, post-refund customer feedback, and full-stack observability.

---

## Problem

Disconnected after-sales tools create duplicate refunds, conflicting item statuses, manual operational overhead, and weak audit history. This platform provides a single role-based workspace uniting customers, warehouse inspectors, refund analysts, and operations managers around a single source of truth.

---

## Features

- **Fraud risk scoring** — a dedicated `fraud-risk-service` flags suspicious return requests for analyst review without making refund decisions.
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

The platform runs as a microservices architecture composed of four Spring Boot services, a Python 3.11 FastAPI fraud-risk service, a React frontend served via Nginx in containers, a multi-tenant MongoDB 7 instance, and a Dockerized Prometheus + Grafana observability layer. The backend calls the fraud-risk service to score returns from a versioned model file; if that service is unavailable, returns continue without a score.

### Current Service Flow

```mermaid
flowchart TB
    subgraph presentation[Presentation Layer]
        direction LR
        frontend[React Frontend]
    end

    subgraph application[Application Layer]
        direction LR
        backend[Core Backend API]
    end

    subgraph microservices[Microservices Layer]
        direction LR
        feedback[Feedback Service]
        notification[Notification Service]
        audit[Audit Service]
    end

    subgraph intelligence[Intelligence Layer]
        direction LR
        fraud[Fraud-Risk Service]
    end

    subgraph data[Data and Model Layer]
        direction LR
        mongo[(MongoDB)]
        model[Versioned Model File]
    end

    subgraph observability[Observability Layer]
        direction LR
        prometheus[Prometheus]
        grafana[Grafana]
    end

    frontend -->|Return and refund requests| backend
    frontend -->|Feedback submission| feedback
    backend -->|Notification events| notification
    backend -->|Audit events| audit
    backend -->|Risk scoring| fraud
    backend --> mongo
    feedback --> mongo
    notification --> mongo
    audit --> mongo
    model -->|Loaded at startup| fraud
    prometheus -.->|Scrapes metrics| backend
    prometheus -.->|Scrapes metrics| feedback
    prometheus -.->|Scrapes metrics| notification
    prometheus -.->|Scrapes metrics| audit
    prometheus -.->|Scrapes metrics| fraud
    prometheus -->|Dashboards| grafana

    classDef presentationNode fill:#E0F2FE,stroke:#0284C7,color:#0C4A6E,stroke-width:2px
    classDef applicationNode fill:#EDE9FE,stroke:#7C3AED,color:#3B0764,stroke-width:2px
    classDef serviceNode fill:#ECFDF5,stroke:#059669,color:#064E3B,stroke-width:2px
    classDef dataNode fill:#FFF7ED,stroke:#EA580C,color:#7C2D12,stroke-width:2px
    classDef observabilityNode fill:#FDF2F8,stroke:#DB2777,color:#831843,stroke-width:2px

    class frontend presentationNode
    class backend,feedback applicationNode
    class notification,audit,fraud serviceNode
    class mongo,model dataNode
    class prometheus,grafana observabilityNode
```

### Component Breakdown

| Component | Technology | Docker Port | Local Port | Data Store |
|---|---|---|---|---|
| **Frontend** | React 19, TypeScript, Vite, Tailwind CSS | `3002:80` | `5173` | — |
| **Backend API** | Java 17, Spring Boot 3.3, Spring Data MongoDB | `8090:8080` | `8080` | `return_refund_db` |
| **Notification Service** | Java 17, Spring Boot 3.3, Spring Data MongoDB | `8081:8081` | `8081` | `notification_db` |
| **Audit Service** | Java 17, Spring Boot 3.3, Spring Data MongoDB | `8082:8082` | `8082` | `audit_db` |
| **Feedback Service** | Java 17, Spring Boot 3.3, Spring Data MongoDB | `8084:8084` | `8084` | `capsule_feedback` |
| **Fraud Risk Service** | Python 3.11, FastAPI, scikit-learn/XGBoost | `8085:8085` | `8085` | Versioned model file (`model/model_v1.joblib`) |
| **MongoDB** | MongoDB Community 7.0 | `27017:27017` | `27017` | All 4 databases |
| **Prometheus** | Prometheus 2.x (`prom/prometheus`) | `9091:9090` | — | Scrape target storage |
| **Grafana** | Grafana 10+ (`grafana/grafana`) | `3001:3000` | — | Provisioned dashboards |

> **Port Remapping Note:** In Docker Compose, Frontend (`3002`), Backend (`8090`), Prometheus (`9091`), and Grafana (`3001`) use remapped host ports to avoid conflicts with common local services. The fraud-risk service is exposed on its standard port (`8085`). Internal service-to-service communication on `capsule-net` uses standard ports (e.g. `backend:8080`, `fraud-risk-service:8085`, `mongodb:27017`).

---

## Repository Layout

```text
.
├── frontend/                     # React SPA (TypeScript, Vite, Tailwind CSS, Recharts)
├── backend/                      # Core return & refund domain API (Spring Boot 3.3)
├── notification-service/         # Event notification microservice (Spring Boot 3.3)
├── audit-service/                # Central compliance audit log microservice (Spring Boot 3.3)
├── feedback-service/             # Post-refund CSAT rating microservice (Spring Boot 3.3)
├── fraud-risk-service/           # FastAPI return fraud-risk scoring service and model-training tools
├── monitoring/                   # Observability provisioning configuration
│   ├── prometheus/               # prometheus.yml (scrape configs), alerts.yml (29 alerting rules)
│   └── grafana/                  # Provisioning configuration and dashboard JSONs
│       ├── provisioning/         # Datasource and dashboard provider YAMLs
│       └── dashboards/           # 6 provisioned service and fraud-risk dashboards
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
├── docker-compose.yml            # Multi-container orchestration (9 default containers + optional training tools)
└── .github/workflows/ci.yml      # GitHub Actions CI pipeline (test & build verification)
```

---

## Tech Stack

| Technology | Category | Where Used | Purpose |
|---|---|---|---|
| **Java 17 / Spring Boot 3.3.4** | Backend Services | `backend/`, `notification-service/`, `audit-service/`, `feedback-service/` | REST microservices runtime, Spring Data MongoDB, Micrometer metrics, Actuator health |
| **Python 3.11 / FastAPI** | Fraud Risk Service | `fraud-risk-service/` | Serves model-based return risk scores, health checks, and Prometheus metrics |
| **MongoDB 7.0** | Database | Docker Compose, Kind Kubernetes, Local | Multi-tenant persistent document store for the 4 Java microservices |
| **React 19 / TypeScript** | Frontend | `frontend/` | Role-based SPA (Customer, Inspector, Analyst, Operations) |
| **Vite / Tailwind CSS** | Frontend Tooling | `frontend/` | Fast HMR dev server, optimized production bundle, utility-first CSS |
| **Docker & Docker Compose** | Containerization | `docker-compose.yml`, 7 `Dockerfile`s | Local development stack, multi-stage builds (Maven JRE / Python / Vite Nginx), shared bridge network, and an optional model-training tools profile |
| **Kubernetes (Kind)** | Orchestration | `k8s/` | Declarative container orchestration, NodePort services (`30080`–`30085`), ConfigMaps, Secrets, metrics-server, Backend HPA |
| **Ansible** | Infrastructure Automation | `ansible/` | Automated preflight environment checks, image deployment, health verification, and rollback playbooks |
| **Jenkins** | CI/CD Pipeline | `Jenkinsfile`, Docker agent | Automated pipeline for unit/integration testing, multi-stage Docker builds, and Nexus image registry publishing |
| **Prometheus** | Metrics & Alerting | `monitoring/prometheus/` (Docker Compose) | Pull-based metrics scraper (15s interval) and alerting engine evaluating 29 rules, including fraud-risk distribution drift |
| **Grafana** | Visualization | `monitoring/grafana/` (Docker Compose) | Provisioned golden-signal dashboards, custom SLI visualization, and 30-day error budget tracking |

---

## Prerequisites

- **Docker and Docker Compose** (recommended for full stack): Docker Engine 24+ / Docker Desktop with Compose v2.
- **For Local Development (without Docker):**
  - Node.js 20+ and npm 10+
  - OpenJDK 17+
  - Python 3.11+
  - Apache Maven 3.8+
  - MongoDB Community Edition 7.0 listening on `localhost:27017`

---

## Getting Started

### 1. Docker Compose (Recommended)

Bring up all 9 default containers (4 Java services, the FastAPI fraud-risk service, frontend, MongoDB, Prometheus, and Grafana) with a single command:

```bash
docker compose up --build -d
```

The model-training container is intentionally excluded from the default stack. Use the `tools` Compose profile to generate the synthetic dataset or retrain the model; see the [fraud-risk-service README](fraud-risk-service/README.md).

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
| **Fraud Risk Service** | [http://localhost:8085](http://localhost:8085) | Model scoring API; health at `/health`, interactive API docs at `/docs` |
| **Prometheus** | [http://localhost:9091](http://localhost:9091) | Metrics browser, target health, and alert rules |
| **Grafana** | [http://localhost:3001](http://localhost:3001) | Dashboards (**Username:** `admin` / **Password:** `admin`) |

#### Health Check Verification

Verify that all microservice health probes and metrics endpoints are operational:

```bash
curl -s http://localhost:8090/actuator/health
curl -s http://localhost:8081/actuator/health
curl -s http://localhost:8082/actuator/health
curl -s http://localhost:8084/actuator/health
curl -s http://localhost:8085/health
```

---

### 2. Local Development (Without Docker)

1. Ensure MongoDB 7 is running locally on port `27017`.
2. Start the four Java microservices and the Python fraud-risk service in separate terminal windows:

```bash
# Terminal 1: Notification Service
cd notification-service && mvn spring-boot:run

# Terminal 2: Audit Service
cd audit-service && mvn spring-boot:run

# Terminal 3: Fraud Risk Service
cd fraud-risk-service
python -m pip install -r app/requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8085

# Terminal 4: Core Backend API
cd backend && mvn spring-boot:run -Dspring-boot.run.arguments="--services.fraud-risk.url=http://localhost:8085/score"

# Terminal 5: Feedback Service
cd feedback-service && mvn spring-boot:run
```

3. Start the frontend development server:

```bash
# Terminal 6: Frontend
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
- **Fraud-risk service:** availability, model prediction volume, prediction latency, and the distribution of LOW, MEDIUM, and HIGH risk bands from its Prometheus `/metrics` endpoint.
- **Four Golden Signals per Java service:** Latency (p50, p95, p99 via histogram quantiles), Traffic (requests/sec by route), Errors (5xx HTTP error ratio %), and Saturation (JVM heap utilization % and process CPU %).
- **Custom Business SLIs:**
  - `capsule_refunds_processed_total` (tracked by outcome: `success` / `failure`)
  - `capsule_refund_processing_duration_seconds` (timer for payment processing)
  - `capsule_return_requests_total` (counter partitioned by lifecycle stage)
  - `capsule_notifications_sent_total` (counter partitioned by channel and status)
  - `capsule_audit_events_written_total` (counter partitioned by event type)
  - `capsule_feedback_submitted_total` (counter partitioned by rating bucket: `1-2`, `3`, `4-5`)
  - `fraud_risk_predictions_total` (counter of successful model scores)
  - `fraud_risk_predictions_by_band_total` (counter partitioned by `LOW`, `MEDIUM`, and `HIGH` risk band)
  - `fraud_risk_prediction_latency_seconds` (histogram of model scoring time)
- **Error Budget & Burn Rate:** Real-time 30-day availability error budget tracking (`Error Budget = 1 - SLO Target`).

### Provisioned Grafana Dashboards
Navigate to **Dashboards → Capsule** in Grafana ([http://localhost:3001](http://localhost:3001)):
1. **Capsule Service Overview:** Platform-wide health overview, active scrape targets, aggregate traffic, and error ratios.
2. **Capsule Backend Service:** Golden signals, custom refund SLIs, and an **Error Budget Remaining** gauge panel.
3. **Capsule Notification Service:** Golden signals and notification dispatch rates by channel.
4. **Capsule Audit Service:** Golden signals and immutable audit write throughput.
5. **Capsule Feedback Service:** Golden signals and customer CSAT rating distributions.
6. **Capsule Fraud Risk Service:** Model availability, score volume, risk-band distribution, and prediction latency.

### Prometheus Alerting Rules
Prometheus ([http://localhost:9091/alerts](http://localhost:9091/alerts)) evaluates 29 production-grade rules: 7 for each Java service and one fraud-risk distribution-drift warning.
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
| **Fraud Risk Service** | `http://localhost:8085` | `POST /score`<br/>`GET /health`<br/>`GET /metrics` | Scores a return with the versioned model; the backend treats a service failure as unscored rather than blocking the refund flow |

Interactive OpenAPI specifications are available at `/swagger-ui.html` on the Spring Boot services and at `/docs` on the FastAPI fraud-risk service. Postman collection: [`docs/testing/Return_Refund_Microservices.postman_collection.json`](docs/testing/Return_Refund_Microservices.postman_collection.json).

---

## Data Stores

MongoDB 7.0 serves as the isolated persistent data store for the four Java services. The fraud-risk service reads its versioned model file and does not own a MongoDB database:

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
- **Kubernetes / Kind (`k8s/`):** Declarative orchestration manifests for deploying the full microservices topology to a local Kind cluster. Includes multi-replica Deployments, NodePort Services (`30080`–`30085`), ConfigMaps, Secrets, `metrics-server` integration, and Horizontal Pod Autoscalers (HPA) for the backend. See [Docker & K8s Implementation Guide](docs/devops/docker-k8s-Implementation_Final.md).
- **Ansible Automation (`ansible/`):** Repeatable playbooks for preflight environment validation, automated Kubernetes deployments using versioned image tags, smoke test execution, and one-command rollback capabilities. See [Ansible Implementation Guide](docs/devops/Ansible_Implementation_Final.md) and [Ansible README](ansible/README.md).

---

## Assumptions and Limitations

- **Fraud Risk Scoring:** The model is trained on synthetic bootstrap data, not real customer fraud labels. Its score is advisory only; a service outage leaves the return unscored and never blocks refund processing.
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
| **ITSM & ServiceNow Governance (Capsule 9)** | | |
| [itsm/incident-management.md](itsm/incident-management.md) | ITSM | ITIL 4 Incident Management workflow, P1–P4 matrix, and escalation ladder |
| [itsm/problem-management.md](itsm/problem-management.md) | ITSM | Problem Management process, 5 Whys RCA template, and KEDB records |
| [itsm/change-management.md](itsm/change-management.md) | ITSM | Change Management policies, RFC templates, standard/normal/emergency CAB flows |
| [itsm/service-catalog.md](itsm/service-catalog.md) | ITSM | ITIL Service Catalog with 5 microservice offerings and SLA commitments |
| [itsm/integration-map.md](itsm/integration-map.md) | ITSM / SRE | Integration map connecting Capsule-8 SRE SLOs & alerts to ServiceNow ITSM |
| [servicenow/configuration-notes.md](servicenow/configuration-notes.md) | ServiceNow | ServiceNow implementation notes with screenshot evidence across 6 categories |
| **Demos & Walkthroughs** | | |
| [docs/demo/demo-itil-servicenow.md](docs/demo/demo-itil-servicenow.md) | Demo | Comprehensive presentation guide and speaker script for ITIL 4 & ServiceNow |
| [docs/demo/demo-sre-observabillity.md](docs/demo/demo-sre-observabillity.md) | Demo | Presentation notes for SRE observability, custom metrics, and Prometheus SLOs |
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
| [docs/ai-ml/HOW-AI-WORKS.md](docs/ai-ml/HOW-AI-WORKS.md) | AI / ML | Plain-language overview of fraud risk scoring for return requests |
| [fraud-risk-service/README.md](fraud-risk-service/README.md) | AI / ML | Dataset generation and model-training commands for the fraud-risk service |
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
