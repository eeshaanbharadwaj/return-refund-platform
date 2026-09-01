# Return & Refund Platform - Architecture Overview

## 🏗️ System Architecture Diagram

```mermaid
graph TB
    subgraph "Client Layer"
        UI[("🖥️ React Frontend<br/>Port 5173")]
        
        subgraph "Client Roles"
            Customer["👤 Customer"]
            Inspector["🔍 Inspector"]
            Analyst["📊 Analyst"]
            Operations["⚙️ Operations"]
        end
        
        UI --> Customer
        UI --> Inspector
        UI --> Analyst
        UI --> Operations
    end
    
    subgraph "API Gateway & Main Backend"
        LB["⚡ Load Balancer<br/>nginx/Spring Cloud Gateway"]
        
        Backend["🔌 Spring Boot Backend<br/>Port 8080<br/>REST API + Business Logic"]
    end
    
    subgraph "Microservices"
        NotifService["📧 Notification Service<br/>Port 8081<br/>Event Handler"]
        AuditService["📝 Audit Service<br/>Port 8082<br/>Immutable Logs"]
        FeedbackService["⭐ Feedback Service<br/>Port 8084<br/>Customer Ratings"]
    end
    
    subgraph "Data Layer"
        MainDB["🗄️ MongoDB - Main DB<br/>Port 27017<br/>return_refund_db"]
        NotifDB["🗄️ MongoDB - Notifications<br/>Port 27017<br/>notification_db"]
        AuditDB["🗄️ MongoDB - Audit<br/>Port 27017<br/>audit_db"]
        FeedbackDB["🗄️ MongoDB - Feedback<br/>Port 27017<br/>capsule_feedback"]
    end
    
    subgraph "External Services"
        Email["📬 Email Service"]
        SMS["📱 SMS Service"]
        Analytics["📈 Analytics Engine"]
    end
    
    %% Client to API Layer
    Customer -->|HTTP REST| UI
    Inspector -->|HTTP REST| UI
    Analyst -->|HTTP REST| UI
    Operations -->|HTTP REST| UI
    
    UI -->|REST API Calls| LB
    LB -->|Request Routing| Backend
    
    %% Backend to Microservices
    Backend -->|Event Publish| NotifService
    Backend -->|Event Publish| AuditService
    Backend -->|API Call| FeedbackService
    
    %% Microservices Communication
    NotifService -->|Status Updates| Backend
    AuditService -->|Audit Query| Backend
    FeedbackService -->|Feedback Query| Backend
    
    %% Data Persistence
    Backend -->|Read/Write| MainDB
    NotifService -->|Read/Write| NotifDB
    AuditService -->|Write/Read| AuditDB
    FeedbackService -->|Read/Write| FeedbackDB
    
    %% External Services
    NotifService -->|Send Email| Email
    NotifService -->|Send SMS| SMS
    Backend -->|Submit Metrics| Analytics
    
    %% Styling
    classDef client fill:#e1f5ff,stroke:#01579b,stroke-width:2px,color:#000
    classDef service fill:#f3e5f5,stroke:#4a148c,stroke-width:2px,color:#000
    classDef data fill:#e8f5e9,stroke:#1b5e20,stroke-width:2px,color:#000
    classDef gateway fill:#fff3e0,stroke:#e65100,stroke-width:2px,color:#000
    classDef external fill:#fce4ec,stroke:#880e4f,stroke-width:2px,color:#000
    
    class UI,Customer,Inspector,Analyst,Operations client
    class NotifService,AuditService,FeedbackService,Backend service
    class MainDB,NotifDB,AuditDB,FeedbackDB data
    class LB gateway
    class Email,SMS,Analytics external
```

---

## 📋 API Flow & Request Lifecycle

### Return Request Creation Flow
```mermaid
sequenceDiagram
    participant Customer as Customer (UI)
    participant Backend as Backend API<br/>8080
    participant AuditSvc as Audit Service<br/>8082
    participant NotifSvc as Notification Service<br/>8081
    participant MainDB as MongoDB<br/>Main DB
    participant AuditDB as MongoDB<br/>Audit DB
    
    Customer->>Backend: POST /returns<br/>(Create Return Request)
    activate Backend
    
    Backend->>MainDB: Insert new return record
    MainDB-->>Backend: Success (ID)
    
    Backend->>AuditSvc: POST /audit-logs<br/>(Log state change)
    activate AuditSvc
    AuditSvc->>AuditDB: Insert audit record
    AuditDB-->>AuditSvc: Success
    AuditSvc-->>Backend: Success
    deactivate AuditSvc
    
    Backend->>NotifSvc: POST /notify<br/>(Send confirmation)
    activate NotifSvc
    NotifSvc-->>Backend: Queued
    deactivate NotifSvc
    
    Backend-->>Customer: 201 Created<br/>{return_id}
    deactivate Backend
    
    NotifSvc->>Customer: Email: "Return request received"
```

### Refund Approval Flow
```mermaid
sequenceDiagram
    participant Analyst as Analyst (UI)
    participant Backend as Backend API<br/>8080
    participant FeedbackSvc as Feedback Service<br/>8084
    participant AuditSvc as Audit Service<br/>8082
    participant MainDB as MongoDB<br/>Main DB
    
    Analyst->>Backend: PUT /returns/{id}/approve<br/>(Approve Refund)
    activate Backend
    
    Backend->>MainDB: Update status to APPROVED<br/>(Idempotent check)
    MainDB-->>Backend: Success
    
    Backend->>AuditSvc: POST /audit-logs<br/>(Log approval)
    AuditSvc-->>Backend: Success
    
    Backend->>FeedbackSvc: GET /feedback/{return_id}<br/>(Check for feedback)
    FeedbackSvc-->>Backend: Rating & comments (if available)
    
    Backend-->>Analyst: 200 OK<br/>{approval_details}
    deactivate Backend
```

---

## 🔄 CRUD Responsibilities by Service

### 1. **Main Backend Service (Port 8080)**
Main orchestrator handling return lifecycle and business logic.

| Resource | Create | Read | Update | Delete |
|----------|--------|------|--------|--------|
| **Return Requests** | ✅ POST /returns | ✅ GET /returns/{id} | ✅ PUT /returns/{id} | ❌ No delete (audit) |
| **Inspection Records** | ✅ POST /returns/{id}/inspect | ✅ GET /returns/{id}/inspection | ✅ PUT /returns/{id}/inspect | ❌ No delete |
| **Refund Decisions** | ✅ POST /returns/{id}/approve\|reject | ✅ GET /returns/{id}/decision | ✅ PUT /returns/{id}/decision | ❌ No delete |
| **Disposition Orders** | ✅ POST /returns/{id}/disposition | ✅ GET /returns/{id}/disposition | ✅ PUT /returns/{id}/disposition | ❌ No delete |
| **Analytics Data** | ✅ Generate metrics | ✅ GET /analytics | ❌ Calculated only | ❌ No delete |

**Database:** MongoDB collection `returns` in `return_refund_db`
**Responsibilities:** 
- Business logic validation
- Idempotent operation checks (prevent duplicate refunds)
- Return status orchestration
- API gateway for all frontend requests

---

### 2. **Notification Service (Port 8081)**
Handles all asynchronous notifications and event processing.

| Resource | Create | Read | Update | Delete |
|----------|--------|------|--------|--------|
| **Notifications** | ✅ POST /notifications (internal) | ✅ GET /notifications/{id} | ✅ PUT /notifications/{id}/status | ✅ DELETE /notifications/{id} |
| **Notification Preferences** | ✅ POST /preferences | ✅ GET /preferences/{userId} | ✅ PUT /preferences/{userId} | ✅ DELETE /preferences/{userId} |
| **Message Templates** | ✅ POST /templates | ✅ GET /templates | ✅ PUT /templates/{id} | ✅ DELETE /templates/{id} |
| **Send History** | ✅ Auto-logged | ✅ GET /history | ❌ Read-only | ❌ No delete (audit) |

**Database:** MongoDB collection `notifications` in `notification_db`
**Responsibilities:**
- Listen for return status change events
- Send email/SMS notifications
- Maintain delivery status
- Retry failed notifications
- Customer preference management

---

### 3. **Audit Service (Port 8082)**
Maintains immutable append-only audit trail for compliance.

| Resource | Create | Read | Update | Delete |
|----------|--------|------|--------|--------|
| **Audit Logs** | ✅ POST /audit-logs (append-only) | ✅ GET /audit-logs | ✅ GET /audit-logs/{id} | ❌ Immutable |
| **Audit Queries** | ✅ POST /queries | ✅ GET /queries | ❌ Read-only | ❌ No delete |
| **Compliance Reports** | ✅ Auto-generated | ✅ GET /reports | ❌ Calculated | ❌ No delete |

**Database:** MongoDB collection `audit_logs` in `audit_db` (capped collection for performance)
**Responsibilities:**
- Log ALL state changes (Create, Update, Delete operations)
- Record WHO made the change
- Record WHEN the change occurred
- Record WHAT changed (delta)
- Provide compliance audit trail
- Support regulatory requirements (SOX, PCI-DSS)

---

### 4. **Feedback Service (Port 8084)**
Collects and aggregates customer satisfaction data.

| Resource | Create | Read | Update | Delete |
|----------|--------|------|--------|--------|
| **Feedback Records** | ✅ POST /feedback | ✅ GET /feedback/{id} | ✅ PUT /feedback/{id} | ❌ No delete |
| **Ratings Aggregate** | ✅ Auto-generated | ✅ GET /ratings/summary | ❌ Calculated | ❌ No delete |
| **Comments** | ✅ POST /feedback/{id}/comments | ✅ GET /feedback/{id}/comments | ✅ PUT /feedback/{id}/comments | ✅ DELETE /feedback/{id}/comments |
| **Sentiment Analysis** | ✅ Auto-generated | ✅ GET /sentiment | ❌ Calculated | ❌ No delete |

**Database:** MongoDB collection `feedback` in `capsule_feedback`
**Responsibilities:**
- Collect 1-5 star ratings
- Store customer comments
- Aggregate satisfaction metrics
- Display on operations dashboard
- Support for feedback-based improvements

---

## 🔌 Service Endpoints Summary

### Backend Service (Port 8080)
```
Customer Management:
  POST   /returns                      → Create return request
  GET    /returns                      → List all returns
  GET    /returns/{id}                 → Get return details
  PUT    /returns/{id}                 → Update return request

Inspection Workflow:
  POST   /returns/{id}/inspect         → Record inspection
  GET    /returns/{id}/inspection      → Get inspection details
  PUT    /returns/{id}/inspect         → Update inspection

Refund Management:
  POST   /returns/{id}/approve         → Approve refund
  POST   /returns/{id}/reject          → Reject refund
  GET    /returns/{id}/decision        → Get refund decision

Disposition:
  POST   /returns/{id}/disposition     → Create disposition order
  GET    /returns/{id}/disposition     → Get disposition status

Analytics & Monitoring:
  GET    /analytics                    → Get KPIs & metrics
  GET    /health                       → Health check
  GET    /swagger-ui.html              → API documentation
```

### Notification Service (Port 8081)
```
Notifications:
  GET    /notifications                → List notifications
  GET    /notifications/{id}           → Get notification detail
  PUT    /notifications/{id}/status    → Update status (delivered/failed)

Preferences:
  POST   /preferences                  → Set notification preferences
  GET    /preferences/{userId}         → Get user preferences
  PUT    /preferences/{userId}         → Update preferences
```

### Audit Service (Port 8082)
```
Audit Logs:
  POST   /audit-logs                   → Create audit entry
  GET    /audit-logs                   → Query audit logs (with filtering)
  GET    /audit-logs/{id}              → Get specific audit entry

Compliance:
  GET    /reports/compliance           → Generate compliance report
  GET    /health                       → Service health
```

### Feedback Service (Port 8084)
```
Feedback:
  POST   /feedback                     → Submit feedback
  GET    /feedback/{id}                → Get feedback details
  PUT    /feedback/{id}                → Update feedback
  GET    /feedback/summary             → Get aggregated ratings

Analytics:
  GET    /ratings/summary              → Rating summary
  GET    /sentiment                    → Sentiment analysis
```

---

## 🗄️ MongoDB Database Schema

### Main Database (`return_refund_db`)
```javascript
// Collections:
// 1. returns
{
  _id: ObjectId,
  customerId: String,
  orderId: String,
  items: [{
    productId: String,
    sku: String,
    quantity: Number,
    reason: String
  }],
  status: "INITIATED|PENDING_INSPECTION|INSPECTED|APPROVED|REJECTED|REFUNDED",
  createdAt: ISODate,
  updatedAt: ISODate,
  inspection: {
    performedBy: String,
    condition: "UNOPENED|DEFECTIVE|DAMAGED",
    notes: String,
    timestamp: ISODate
  },
  refund: {
    amount: Number,
    approvedBy: String,
    decision: "APPROVED|REJECTED",
    reason: String,
    timestamp: ISODate
  },
  disposition: {
    type: "RESALE|REFURBISHMENT|DISPOSAL",
    warehouseLocation: String,
    timestamp: ISODate
  }
}

// 2. analytics (materialized view)
{
  _id: ObjectId,
  date: ISODate,
  totalReturns: Number,
  averageProcessingTime: Number,
  approvalRate: Number,
  refundVolume: Number,
  dispositionBreakdown: {}
}
```

### Notification Database (`notification_db`)
```javascript
{
  _id: ObjectId,
  returnId: String,
  userId: String,
  type: "EMAIL|SMS|PUSH",
  subject: String,
  body: String,
  status: "QUEUED|SENT|DELIVERED|FAILED",
  sentAt: ISODate,
  deliveredAt: ISODate,
  retryCount: Number,
  error: String
}
```

### Audit Database (`audit_db`)
```javascript
{
  _id: ObjectId,
  entityId: String,
  entityType: "RETURN|INSPECTION|REFUND",
  action: "CREATE|UPDATE|DELETE",
  performedBy: String,
  timestamp: ISODate,
  oldValues: Object,
  newValues: Object,
  changeDescription: String,
  ipAddress: String
}
```

### Feedback Database (`capsule_feedback`)
```javascript
{
  _id: ObjectId,
  returnId: String,
  customerId: String,
  rating: Number, // 1-5
  comment: String,
  sentiment: "POSITIVE|NEUTRAL|NEGATIVE",
  submittedAt: ISODate,
  respondedAt: ISODate,
  response: String
}
```

---

## 🚀 Deployment Architecture

### Local Development (Docker Compose)
```yaml
services:
  mongodb:
    image: mongo:7.0
    ports:
      - "27017:27017"
    volumes:
      - mongo-data:/data/db
  
  backend:
    build: ./backend
    ports:
      - "8080:8080"
    depends_on:
      - mongodb
    environment:
      - SPRING_DATA_MONGODB_URI=mongodb://mongodb:27017
  
  notification-service:
    build: ./notification-service
    ports:
      - "8081:8081"
    depends_on:
      - mongodb
  
  audit-service:
    build: ./audit-service
    ports:
      - "8082:8082"
    depends_on:
      - mongodb
  
  feedback-service:
    build: ./feedback-service
    ports:
      - "8084:8084"
    depends_on:
      - mongodb
  
  frontend:
    build: ./frontend
    ports:
      - "5173:5173"
    depends_on:
      - backend
```

### Production Architecture (Cloud-Ready)
```
┌─────────────────────────────────────────────┐
│        Azure / Cloud Provider               │
├─────────────────────────────────────────────┤
│                                             │
│  ┌──────────────────────────────────────┐  │
│  │    Application Gateway / CDN         │  │
│  │  (TLS/SSL + Static Assets)           │  │
│  └──────────────────────────────────────┘  │
│                  │                         │
│         ┌────────┴────────┐               │
│         ▼                 ▼               │
│  ┌─────────────┐   ┌──────────────────┐  │
│  │ Frontend    │   │ Service Mesh     │  │
│  │ Container   │   │ (Istio/Linkerd)  │  │
│  └─────────────┘   │                  │  │
│                    │  ┌─────────────┐ │  │
│                    │  │ Microservices
│                    │  │ (Containers) │ │  │
│                    │  └─────────────┘ │  │
│                    └──────────────────┘  │
│                         │               │
│         ┌───────────────┴─────────────┐ │
│         ▼                             ▼ │
│  ┌──────────────────┐    ┌─────────────────┐
│  │ Azure Database   │    │ Managed Cache   │
│  │ for MongoDB      │    │ (Redis)         │
│  └──────────────────┘    └─────────────────┘
│                                             │
└─────────────────────────────────────────────┘
```

---

## 🔐 Security Considerations

| Layer | Security Measure |
|-------|-----------------|
| **Network** | HTTPS/TLS encryption, VPC isolation |
| **API** | Rate limiting, API keys, OAuth 2.0 |
| **Database** | Encryption at rest, access control, backup |
| **Application** | Input validation, parameterized queries, CORS |
| **Audit** | Immutable audit logs, compliance reporting |

---

## 📊 Scalability & Performance

| Component | Scaling Strategy |
|-----------|------------------|
| **Frontend** | CDN distribution, static asset caching |
| **Backend** | Horizontal scaling with load balancer |
| **Microservices** | Container orchestration (Kubernetes) |
| **Database** | MongoDB sharding, connection pooling |
| **Notifications** | Message queue (RabbitMQ/Kafka) for async |

---

## 🎯 Key Design Patterns

1. **Microservices Architecture** - Independent services, loosely coupled
2. **Event-Driven** - Async communication via notifications
3. **Audit Trail** - Immutable event log for compliance
4. **Idempotent Operations** - Prevent duplicate refunds
5. **API Gateway** - Single entry point for all clients
6. **Repository Pattern** - Abstraction over MongoDB
7. **Role-Based Access Control** - Fine-grained permissions

---

## 📞 Support & Contact

For architecture questions or deployment support, refer to:
- [Microservices Documentation](./microservices.md)
- [API Documentation](http://localhost:8080/swagger-ui.html)
- [Implementation Roadmap](./docs/IMPLEMENTATION_ROADMAP.md)
