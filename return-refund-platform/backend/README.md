<<<<<<< HEAD
# Return & Refund Platform — Backend (Spring Boot)

A simple, beginner-friendly REST API for the Return & Refund capsule project.
Built with **Spring Boot**, **Spring Data JPA**, and an in-memory **H2 database**.

---

## 1. Tech Stack

| Layer            | Technology            | Why                                          |
|------------------|-----------------------|----------------------------------------------|
| Language         | Java 17               | Modern LTS Java                              |
| Framework        | Spring Boot 3.3       | Rapid REST API development                   |
| Data access      | Spring Data JPA       | CRUD without writing SQL                      |
| Database         | H2 (in-memory)        | Zero setup, resets on restart, great for demos |
| Build tool       | Maven                 | Dependency management + run/build            |

---

## 2. Folder Structure

```
backend/
├── pom.xml                       # Maven dependencies & build config
└── src/main
    ├── java/com/capsule/returnrefund
    │   ├── ReturnRefundApplication.java     # App entry point (main method)
    │   ├── config/
    │   │   └── DataSeeder.java              # Loads sample data on startup
    │   ├── controller/
    │   │   └── ReturnRequestController.java # REST endpoints (web layer)
    │   ├── service/
    │   │   └── ReturnRequestService.java    # Business logic
    │   ├── repository/
    │   │   └── ReturnRequestRepository.java # Database access (JPA)
    │   ├── model/
    │   │   ├── ReturnRequest.java           # JPA entity (DB table)
    │   │   └── ReturnStage.java             # Enum of lifecycle stages
    │   ├── dto/
    │   │   ├── CreateReturnRequest.java     # Incoming JSON for create
    │   │   └── UpdateStatusRequest.java     # Incoming JSON for status update
    │   └── exception/
    │       ├── ReturnNotFoundException.java # Custom 404 exception
    │       └── GlobalExceptionHandler.java  # Clean error JSON responses
    └── resources/
        └── application.properties           # Port, H2 & JPA config
```

### How the layers talk to each other

```
HTTP Request
   │
   ▼
Controller  ──►  Service  ──►  Repository  ──►  H2 Database
(REST)          (logic)        (JPA/SQL)
```

---

## 3. How to Run

```bash
# from the backend/ folder
mvn spring-boot:run
```

The API starts at **http://localhost:8080**.

- H2 console (view the data live): **http://localhost:8080/h2-console**
  - JDBC URL: `jdbc:h2:mem:returndb`
  - User: `sa` — Password: *(leave blank)*

---

## 4. REST API Reference

Base URL: `http://localhost:8080/api/returns`

| Method | Endpoint                 | Description                |
|--------|--------------------------|----------------------------|
| POST   | `/api/returns`           | Create a return request    |
| GET    | `/api/returns`           | Get all return requests    |
| GET    | `/api/returns/{id}`      | Get one return request     |
| PUT    | `/api/returns/{id}/status` | Update the return status  |

### 4.1 Create Return Request
**POST** `/api/returns`

Request body:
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
  "requestedAt": "2026-08-06",
  "stage": "REQUESTED",
  "amount": 45.50
}
```

### 4.2 Get All Return Requests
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
    "requestedAt": "2026-08-03",
    "stage": "RECEIVED",
    "amount": 59.99
  }
]
```

### 4.3 Get Return Request by ID
**GET** `/api/returns/1`

Response `200 OK`:
```json
{
  "id": 1,
  "orderId": "ORD-1001",
  "itemId": "ITEM-1",
  "itemName": "Wireless Headphones",
  "reason": "defective",
  "requestedAt": "2026-08-03",
  "stage": "RECEIVED",
  "amount": 59.99
}
```

If not found, `404 Not Found`:
```json
{
  "timestamp": "2026-08-06T10:15:30",
  "status": 404,
  "error": "Not Found",
  "message": "Return request not found with id: 99"
}
```

### 4.4 Update Return Status
**PUT** `/api/returns/1/status`

Request body:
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
  "requestedAt": "2026-08-03",
  "stage": "INSPECTED",
  "amount": 59.99
}
```

Valid stages: `REQUESTED`, `RECEIVED`, `INSPECTED`, `REFUND_APPROVED`, `REFUNDED`.

---

## 5. How the React Frontend Connects

Today the frontend uses **mock services** (see `frontend/src/features/customer/services/customerService.ts`)
that fake network calls with `setTimeout`. To connect to this real backend, replace
those mock functions with real HTTP calls using `fetch`:

```ts
const API_BASE = 'http://localhost:8080/api/returns'

// GET all returns
export async function fetchReturns() {
  const res = await fetch(API_BASE)
  return res.json()
}

// POST a new return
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
  return res.json()
}

// PUT update status
export async function updateStatus(id: number, stage: string) {
  const res = await fetch(`${API_BASE}/${id}/status`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ stage }),
  })
  return res.json()
}
```

### CORS
The React dev server runs on `http://localhost:5173` (Vite). The controller is
annotated with `@CrossOrigin(origins = "http://localhost:5173")` so the browser
is allowed to call the backend during development.

### The connection in one picture
```
React (Vite, :5173)  ──HTTP/JSON──►  Spring Boot API (:8080)  ──►  H2 DB
     UI components         fetch()          REST controllers        (in memory)
```

---

## 6. Talking Points for the Presentation

1. **Layered architecture** — Controller → Service → Repository keeps code organised
   (separation of concerns). Each layer has one job.
2. **Entity = table** — `ReturnRequest` maps to a database row; JPA handles the SQL.
3. **DTOs** — we accept only the fields the client should send; the backend sets
   `id`, `requestedAt`, and initial `stage`.
4. **Validation** — `@Valid` + annotations reject bad input automatically.
5. **Error handling** — one global handler returns clean JSON errors (404 / 400).
6. **H2** — no database install needed; view live data at `/h2-console`.
=======
backend files here
>>>>>>> 9b7e4594581b5becac1e777e515ceea7c2ee6543
