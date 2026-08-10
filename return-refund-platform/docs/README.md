# Return & Refund Platform — Documentation

Full-stack capsule project for managing product returns and refunds.

| Layer | Technology | Port | Folder |
|-------|------------|------|--------|
| Frontend | React + Vite + TypeScript | 5173 | `frontend/` |
| Express API | Node.js + Express | 3000 | `express-api/` |
| Spring Boot API | Java + Spring Boot + JPA | 8080 | `backend/` |
| Database | H2 (in-memory) | — | managed by Spring Boot |

---

## Architecture

```
React UI (:5173)
      │  fetch()
      ▼
Express API (:3000)  ──optional proxy──►  Spring Boot (:8080)  ──►  H2 Database
   in-memory mode                            JPA / REST
```

The **Express API** is the primary HTTP entry point for the React frontend. It can run standalone with seeded in-memory data (`npm install && npm start`), or proxy requests to the **Spring Boot** backend when `USE_SPRING_BOOT=true`.

---

## Quick Start

### 1. Express API (standalone — fastest way to demo)

```bash
cd express-api
npm install
npm start
```

API available at **http://localhost:3000/api/returns**

### 2. Spring Boot + H2 (persistent demo data layer)

```bash
cd backend
mvn spring-boot:run
```

API available at **http://localhost:8080/api/returns**

H2 console: **http://localhost:8080/h2-console** (JDBC URL: `jdbc:h2:mem:returndb`, user: `sa`)

### 3. Express → Spring Boot (full stack)

Terminal 1 — start Spring Boot:

```bash
cd backend && mvn spring-boot:run
```

Terminal 2 — start Express in proxy mode:

```bash
cd express-api
cp .env.example .env
# Edit .env: USE_SPRING_BOOT=true
npm install
npm start
```

Terminal 3 — start React:

```bash
cd frontend
npm install
npm run dev
```

Point frontend `fetch` calls at `http://localhost:3000/api/returns`.

### 4. React frontend

```bash
cd frontend
npm install
npm run dev
```

Opens at **http://localhost:5173**

---

## Express API Reference

Base URL: `http://localhost:3000`

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/health` | Service health + current mode |
| GET | `/api/returns` | List all return requests |
| GET | `/api/returns/:id` | Get one return by id |
| POST | `/api/returns` | Create a return request |
| PUT | `/api/returns/:id/status` | Update return stage |
| DELETE | `/api/returns/:id` | Delete a return (in-memory mode) |

### Sample: Create Return

**POST** `/api/returns`

Request:

```json
{
  "orderId": "ORD-1005",
  "itemId": "ITEM-3",
  "itemName": "Bluetooth Speaker",
  "reason": "not_as_described",
  "amount": 45.50
}
```

Response `201 Created`:

```json
{
  "id": 3,
  "orderId": "ORD-1005",
  "itemId": "ITEM-3",
  "itemName": "Bluetooth Speaker",
  "reason": "not_as_described",
  "requestedAt": "2026-08-10",
  "stage": "REQUESTED",
  "amount": 45.50
}
```

### Sample: Get All Returns

**GET** `/api/returns`

Response `200 OK`:

```json
[
  {
    "id": 1,
    "orderId": "ORD-1001",
    "itemId": "ITEM-1",
    "itemName": "Wireless Headphones",
    "reason": "defective",
    "requestedAt": "2026-08-07",
    "stage": "RECEIVED",
    "amount": 59.99
  }
]
```

### Sample: Get Return by ID

**GET** `/api/returns/1`

Response `200 OK`:

```json
{
  "id": 1,
  "orderId": "ORD-1001",
  "itemId": "ITEM-1",
  "itemName": "Wireless Headphones",
  "reason": "defective",
  "requestedAt": "2026-08-07",
  "stage": "RECEIVED",
  "amount": 59.99
}
```

Not found `404`:

```json
{
  "timestamp": "2026-08-10T15:00:00.000Z",
  "status": 404,
  "error": "Not Found",
  "message": "Return request not found with id: 99"
}
```

### Sample: Update Status

**PUT** `/api/returns/1/status`

Request:

```json
{ "stage": "INSPECTED" }
```

Response `200 OK`:

```json
{
  "id": 1,
  "orderId": "ORD-1001",
  "itemId": "ITEM-1",
  "itemName": "Wireless Headphones",
  "reason": "defective",
  "requestedAt": "2026-08-07",
  "stage": "INSPECTED",
  "amount": 59.99
}
```

Valid stages: `REQUESTED`, `RECEIVED`, `INSPECTED`, `REFUND_APPROVED`, `REFUNDED`.

### Sample: Delete Return

**DELETE** `/api/returns/3`

Response `204 No Content` (empty body)

---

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
