# Java and Spring Boot Demo

**CAP-19 Return & Refund Platform** — how the core API is implemented, tested, and run.


---

## 1. Java and Spring Boot stack

The backend uses Java 17, Spring Boot 3.3.4, Spring Web, Spring Data MongoDB, Jakarta Validation, Actuator, and Maven.

```mermaid
flowchart TB
  C[REST controller] --> S[Service layer]
  S --> R[Spring Data repository]
  R --> M[(MongoDB)]
  S --> N[Notification service]
  S --> A[Audit service]
```

The application is intentionally layered. Controllers handle transport concerns, services own business decisions, repositories handle persistence, and domain models describe the return lifecycle.

## 2. Request lifecycle

1. A controller accepts a validated JSON request.
2. The service applies return, inspection, refund, and disposition rules.
3. A repository persists the return document and timeline data.
4. Notification and audit calls record the outcome.
5. Spring returns a typed JSON response and a meaningful HTTP status.

The backend exposes health and Prometheus actuator endpoints for deployment checks. OpenAPI support provides an interactive API contract for demonstration and testing.

### Testing layers

The Java test suite checks business rules with unit tests, endpoint behavior with MockMvc/API tests, and persistence or application wiring with integration tests. This keeps failures close to the layer that introduced them and gives the deployment pipeline a repeatable quality gate.

### Example business outcome

| Request | Business result |
|---|---|
| Create return | A return document is stored with its initial stage |
| Record inspection | Condition and inspection notes are added to the timeline |
| Approve refund | Decision data is saved and dependent services are notified |
| Reject refund | Rejection reason is returned and the workflow stops |

## 3. Project structure

```text
backend/src/main/java/com/capsule/returnrefund/
├── controller/   # HTTP endpoints
├── dto/          # Request and response contracts
├── model/        # MongoDB documents and enums
├── repository/   # Spring Data persistence
├── service/      # Business rules and orchestration
└── exception/    # Consistent error responses
```

## 4. Test and run the service

```bash
cd backend
mvn test
mvn spring-boot:run
```

The service listens on port `8080` by default and uses `SPRING_DATA_MONGODB_URI` when supplied; otherwise it connects to the local MongoDB instance.

Useful checks during the demo include `GET /actuator/health` for service availability and the SpringDoc Swagger UI for trying request and response examples.

### Key takeaway

Spring Boot provides the runtime foundation, but the important design decision is separation of concerns. That separation makes the API easier to test, explain, and change without mixing HTTP, business rules, and database code.
