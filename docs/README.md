# Return & Refund Platform — Documentation

This project is built around a MongoDB-only persistence model. The main backend is a Java + Spring Boot service that stores return requests, inspection outcomes, refund decisions, and audit events in MongoDB Community Edition.

| Layer | Technology | Port | Folder |
|-------|------------|------|--------|
| Frontend | React + Vite + TypeScript | 5173 | `frontend/` |
| Backend API | Java + Spring Boot + MongoDB | 8080 | `backend/` |
| Optional integration service | Node.js + Express | 3000 | `express-api/` |
| Database | MongoDB Community Edition | 27017 | local MongoDB instance |

---

## Architecture

```text
React UI (:5173)
      │  HTTP/JSON
      ▼
Spring Boot API (:8080) ──► MongoDB Community (:27017)
      │
      └── optional Express API (:3000) for demo or middleware use
```

The primary application flow is: frontend → Spring Boot API → MongoDB. The Express API is optional and is not the primary persistence layer.

---

## Quick Start

### 1. Start MongoDB

Make sure MongoDB Community Edition is running locally.

```powershell
mongosh --eval "db.runCommand({ ping: 1 })"
```

### 2. Start the Spring Boot backend

```bash
cd backend
mvn spring-boot:run
```

Backend base URL:

```text
http://localhost:8080
```

### 3. Start the frontend

```bash
cd frontend
npm install
npm run dev
```

Frontend:

```text
http://localhost:5173
```

### 4. Optional Express API

```bash
cd express-api
npm install
npm start
```

This is optional and may be used for middleware or demo scenarios, but the application data is persisted in MongoDB by the Spring Boot backend.

---

## Backend API Reference

Base URL:

```text
http://localhost:8080/api/returns
```

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/returns` | Create a return request |
| GET | `/api/returns` | Get all return requests |
| GET | `/api/returns/{id}` | Get one return by id |
| PUT | `/api/returns/{id}/status` | Update status |
| PUT | `/api/returns/{id}/inspection` | Record inspection |
| PUT | `/api/returns/{id}/decision` | Approve or reject refund |
| GET | `/api/returns/inspection-queue` | Get inspection queue |
| GET | `/api/returns/analyst/dashboard` | Get analyst dashboard |
| GET | `/api/returns/operations/analytics` | Get operations analytics |

### Example create request

```json
{
  "orderId": "ORD-1005",
  "itemId": "ITEM-3",
  "itemName": "Bluetooth Speaker",
  "reason": "not_as_described",
  "amount": 45.50
}
```

### Example result

```json
{
  "id": "64d9d12345abcd",
  "orderId": "ORD-1005",
  "itemId": "ITEM-3",
  "itemName": "Bluetooth Speaker",
  "reason": "not_as_described",
  "requestedAt": "2026-08-19",
  "stage": "REQUESTED",
  "amount": 45.5
}
```

---

## MongoDB Data Model

The application persists its core data in MongoDB collections such as:

- `return_requests`
- `return_audit_events`

This means the application stores both current return state and lifecycle events for traceability and audit reporting.

---

## Presentation Notes

1. The platform uses MongoDB Community Edition as the single persistent database.
2. The backend is built with Spring Boot and Spring Data MongoDB.
3. Lifecycle events are tracked in MongoDB audit documents, not only the latest status value.
4. The frontend communicates with the backend API on port 8080.
5. The Express service is optional and not the main persistence layer.

---

## Documentation Index

- Requirements
  - [Business Requirements Document (BRD)](requirements/BRD.md)
  - [Functional Requirements Document (FRD)](requirements/FRD.md)
  - [User Stories](requirements/user-stories.md)
- Architecture
  - [Architecture Overview](architecture/ARCHITECTURE.md)
  - [Microservices Architecture](architecture/microservices.md)
- Roadmap
  - [Implementation Roadmap](roadmap/IMPLEMENTATION_ROADMAP.md)
- Standards
  - [Code Formatting](standards/CodeFormatting.md)
  - [Code Comments](standards/CodeComments.md)
  - [Naming Conventions](standards/NamingConventions.md)
  - [Project Code Quality Plan](standards/ProjectCodeQualityPlan.md)
  - [Exception Handling](standards/ExceptionHandling.md)
- Testing
  - [Testing Guide](testing/Testing.md)
  - [Postman Collection: Return & Refund Microservices](testing/Return_Refund_Microservices.postman_collection.json)
- Integrations
  - [Feedback Service Integration](integrations/FEEDBACK_SERVICE_INTEGRATION.md)
- DevOps
  - [Docker and Kubernetes Roadmap](devops/docker-k8s-roadmap.md)
- Reports
  - [Project Assessment Report](reports/PROJECT_ASSESSMENT_REPORT.md)
  - [Internship Code Quality Report](reports/InternshipCodeQualityReport.md)

## Express Folder Structure

```
express-api/
├── server.js                    # App entry point
├── package.json
├── .env.example                 # Environment config template
├── config/
│   └── config.js                # Port, CORS, Spring Boot URL
├── routes/
│   └── returnRoutes.js          # Route definitions
├── controllers/
│   └── returnController.js      # HTTP request/response handlers
├── services/
│   ├── returnService.js         # Business logic + mode switching
│   └── springBootClient.js      # HTTP client for Spring Boot
├── middleware/
│   ├── requestLogger.js         # Request/response logging
│   └── errorHandler.js          # Global error handling
├── data/
│   └── inMemoryStore.js         # Standalone in-memory persistence
├── constants/
│   └── returnStages.js          # Valid lifecycle stages
└── utils/
    └── validation.js            # Request body validation
```

### Layer flow

```
HTTP Request
   │
   ▼
Routes  ──►  Controller  ──►  Service  ──►  InMemoryStore  OR  SpringBootClient
                                              (default)           (USE_SPRING_BOOT=true)
```

---

## Spring Boot API Reference

See [backend/README.md](../backend/README.md) for the Java/Spring Boot layer.

Base URL: `http://localhost:8080/api/returns`

Same JSON contract as Express (minus DELETE, which is Express-only for now).

---

## Connecting the React Frontend

Replace mock service calls with real HTTP requests to the Express API:

```ts
const API_BASE = 'http://localhost:3000/api/returns'

export async function fetchReturns() {
  const res = await fetch(API_BASE)
  if (!res.ok) throw new Error('Failed to fetch returns')
  return res.json()
}

export async function submitReturnRequest(input: SubmitReturnInput) {
  const res = await fetch(API_BASE, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      orderId: input.orderId,
      itemId: input.itemId,
      itemName: input.itemName,
      reason: input.reason,
      amount: input.amount,
    }),
  })
  if (!res.ok) throw new Error('Failed to create return')
  return res.json()
}

export async function updateReturnStatus(id: number, stage: string) {
  const res = await fetch(`${API_BASE}/${id}/status`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ stage }),
  })
  if (!res.ok) throw new Error('Failed to update status')
  return res.json()
}

export async function deleteReturn(id: number) {
  const res = await fetch(`${API_BASE}/${id}`, { method: 'DELETE' })
  if (!res.ok) throw new Error('Failed to delete return')
}
```

CORS is enabled for `http://localhost:5173` on both Express and Spring Boot.

---

## Environment Variables (Express)

| Variable | Default | Description |
|----------|---------|-------------|
| `PORT` | `3000` | Express listen port |
| `USE_SPRING_BOOT` | `false` | Proxy to Spring Boot when `true` |
| `SPRING_BOOT_URL` | `http://localhost:8080` | Spring Boot base URL |
| `CORS_ORIGIN` | `http://localhost:5173` | Allowed frontend origin |

---

## Presentation Talking Points

1. **Two-tier backend** — Express handles HTTP/CORS/logging; Spring Boot owns persistence in H2.
2. **Same JSON contract** — frontend code works against either layer.
3. **Layered architecture** — routes → controllers → services → data/proxy.
4. **Graceful modes** — standalone in-memory for quick demos; proxy mode for full stack.
5. **Observability** — every request, response, and error is logged to the console.
