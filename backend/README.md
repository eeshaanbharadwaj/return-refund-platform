# Return & Refund Platform — Backend

This backend provides the REST API for the return and refund platform. It is built with Spring Boot and uses MongoDB Community Edition as the source of truth for return records and audit events.

---

## 1. Tech Stack

| Layer | Technology | Purpose |
|---|---|---|
| Language | Java 17 | Modern backend runtime |
| Framework | Spring Boot 3.3.4 | REST API and application runtime |
| Database | MongoDB Community | Persistent document storage |
| API layer | Spring Web | Controllers and REST endpoints |
| Validation | Jakarta Bean Validation | Request validation |
| Build tool | Maven | Dependency management and build |
| Testing | JUnit 5, Mockito, MockMvc, Spring Boot Test | Unit, API and integration testing |

---

## 2. Current Architecture

The backend is designed as a layered application:

```
Frontend / UI
    ↓
Express API (optional middleware)
    ↓
Spring Boot REST API
    ↓
MongoDB Database
```

The app handles the full lifecycle of a return:
- create return request
- receive item
- inspect item
- approve or reject refund
- view operations analytics
- track audit timeline

---

## 3. MongoDB Configuration

The MongoDB database is configured in `src/main/resources/application.properties`:

```properties
spring.data.mongodb.uri=${SPRING_DATA_MONGODB_URI:mongodb://localhost:27017/return_refund_db}
spring.data.mongodb.database=${SPRING_DATA_MONGODB_DATABASE:return_refund_db}
```

This means:
- MongoDB is running locally on `localhost:27017`
- the database used by the project is `return_refund_db`
- the app uses MongoDB Community Edition as the only persistent data store

---

## 4. Main Project Structure

```text
backend/
├── pom.xml
├── README.md
├── src/
│   ├── main/
│   │   ├── java/com/capsule/returnrefund/
│   │   │   ├── controller/
│   │   │   ├── dto/
│   │   │   ├── exception/
│   │   │   ├── model/
│   │   │   ├── repository/
│   │   │   ├── service/
│   │   │   └── ReturnRefundApplication.java
│   │   └── resources/
│   │       └── application.properties
│   └── test/java/com/capsule/returnrefund/
│       ├── ReturnRequestServiceMockitoTest.java
│       ├── ReturnRequestServiceIntegrationTest.java
│       └── ReturnRequestControllerApiTest.java
└── target/
```

---

## 5. Core MongoDB Models

### ReturnRequest
The main return record is stored as a MongoDB document.

```java
@Document(collection = "return_requests")
public class ReturnRequest {
    @Id
    private String id;
    private String orderId;
    private String itemId;
    private String itemName;
    private String reason;
    private LocalDate requestedAt;
    private ReturnStage stage;
    private Double amount;
}
```

This means each return request becomes a MongoDB document and is saved in the `return_requests` collection.

### ReturnAuditEvent
Each status change or workflow update is stored as an audit event.

```java
@Document(collection = "return_audit_events")
public class ReturnAuditEvent {
    @Id
    private String id;
    private String returnRequestId;
    private String eventType;
    private ReturnStage stage;
    private LocalDateTime occurredAt;
}
```

This allows the app to keep a timeline of events for every return request.

---

## 6. Repository and Persistence Layer

The repository layer uses Spring Data MongoDB:

```java
@Repository
public interface ReturnRequestRepository extends MongoRepository<ReturnRequest, String> {
}
```

This gives built-in CRUD support for:
- save
- findAll
- findById
- delete
- update operations

---

## 7. How the App Works

When the frontend sends a request:

1. The controller receives the HTTP request.
2. The service processes the business logic.
3. The repository saves or fetches the MongoDB document.
4. The response is returned as JSON to the frontend.

Example flow:

```text
Customer submits return
  -> Controller receives POST /api/returns
  -> Service creates ReturnRequest object
  -> repository.save() stores document in MongoDB
  -> JSON response is returned to the client
```

---

## 8. API Endpoints

Base URL:

```text
http://localhost:8080/api/returns
```

### Main endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/returns` | Create a return request |
| GET | `/api/returns` | Get all return requests |
| GET | `/api/returns/{id}` | Get a single return |
| PUT | `/api/returns/{id}/status` | Update return status |
| PUT | `/api/returns/{id}/inspection` | Record inspection result |
| PUT | `/api/returns/{id}/decision` | Approve or reject refund |
| GET | `/api/returns/inspection-queue` | Get inspection queue |
| GET | `/api/returns/analyst/dashboard` | Get analyst dashboard data |
| GET | `/api/returns/operations/analytics` | Get operations analytics |

---

## 9. Running the Backend

From the project root:

```bash
cd backend
mvn spring-boot:run
```

The backend runs on:

```text
http://localhost:8080
```

---

## 10. Testing

The project includes unit, integration, and API tests.

Run all tests with:

```bash
cd backend
mvn test
```

Included test types:
- unit tests with JUnit 5 + Mockito
- integration tests with Spring Boot Test
- API tests with MockMvc

---

## 11. MongoDB Demo Notes

A useful demonstration of the project is to show:
- the `return_requests` collection for current request state
- the `return_audit_events` collection for status-change history

This shows that the project is not just storing final data, but also preserving the complete workflow history.

---

## 12. Current Status

The backend is currently aligned to the MongoDB-based architecture and is verified to run with the local MongoDB Community database setup.
