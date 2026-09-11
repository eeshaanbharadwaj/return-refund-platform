# Microservices Demo

**CAP-19 Return & Refund Platform** — how independent services collaborate across the return lifecycle.


---

## 1. Service map

Each Spring Boot service owns a focused capability and can be built and deployed independently. MongoDB runs as one engine with separate service databases or collections for this demonstration.

| Service | Port | Responsibility |
|---|---:|---|
| Backend | 8080 | Returns, inspection, refund decisions, analytics |
| Notification | 8081 | Simulated customer notifications |
| Audit | 8082 | Workflow and compliance events |
| Feedback | 8084 | Post-refund ratings and comments |
| MongoDB | 27017 | Persistent document storage |

```mermaid
flowchart TB
  U[React frontend] --> B[Backend :8080]
  B --> N[Notification :8081]
  B --> A[Audit :8082]
  U --> F[Feedback :8084]
  F --> B
  B --> DB[(MongoDB :27017)]
  N --> DB
  A --> DB
  F --> DB
```

The backend is the workflow coordinator. Notification and audit are called when the workflow changes; feedback calls the backend to verify that the refund is complete before accepting customer input.

## 2. Return workflow

```mermaid
stateDiagram-v2
  [*] --> INITIATED
  INITIATED --> RECEIVED
  RECEIVED --> INSPECTED
  INSPECTED --> APPROVED
  INSPECTED --> REJECTED
  APPROVED --> REFUNDED
  REFUNDED --> FeedbackAvailable
  REJECTED --> [*]
  FeedbackAvailable --> [*]
```

The backend orchestrates state transitions. It records audit events and triggers simulated notifications. Feedback is accepted only after the return is `REFUNDED` and the refund status is `PAID`; duplicate feedback is rejected.

### Why split the services

The split makes business responsibilities visible and allows a service to be tested, packaged, and scaled independently. The trade-off is network communication: service URLs, ports, timeouts, health checks, and error responses must be configured consistently. In this project, external payments, carriers, and customer messaging remain simulated integrations.

Each service exposes health information for Docker or Kubernetes probes. Logs and audit events provide the operational trail needed to understand a return when several services participate in one workflow.

### Service boundary principles

| Principle | Demonstration |
|---|---|
| Single responsibility | One service owns one business capability |
| Independent deployment | Each service has its own build and Dockerfile |
| Explicit communication | Services exchange HTTP requests and JSON contracts |
| Failure visibility | Health endpoints, logs, and audit events expose problems |
| Controlled state | Backend rules decide valid workflow transitions |

## 3. End-to-end workflow

1. Create a return from the frontend or REST client.
2. Record receipt and inspection in the backend.
3. Approve or reject the refund.
4. Confirm notification and audit records.
5. For a paid refund, submit one customer rating and view operations analytics.

Run the complete stack with Docker Compose, or use the Kubernetes manifests under `k8s/` for replicated services, probes, configuration, and backend autoscaling.

## 4. Key takeaway

Microservices are useful here because the return platform contains distinct operational capabilities. The benefit is independent ownership and scaling; the cost is that network calls, configuration, observability, and data consistency must be managed deliberately.
