# Return & Refund Platform - Microservices Architecture

## 📚 Table of Contents
1. [Overview](#overview)
2. [Service Breakdown](#service-breakdown)
3. [Communication Patterns](#communication-patterns)
4. [Port Configuration](#port-configuration)
5. [API Endpoints Reference](#api-endpoints-reference)
6. [Data Flow Examples](#data-flow-examples)
7. [Service Dependencies](#service-dependencies)
8. [Deployment & Scaling](#deployment--scaling)

---

## 🎯 Overview

The Return & Refund Platform is built on a **microservices architecture** with Spring Boot as the primary framework. Each service is independently deployable, scalable, and maintains its own data store (polyglot persistence using MongoDB).

### Core Principles
- **Single Responsibility** - Each service owns one business capability
- **Autonomous** - Services can be deployed independently
- **Decoupled** - Minimal direct dependencies between services
- **Observable** - Built-in monitoring, logging, and health checks
- **Resilient** - Graceful degradation and circuit breakers

### Architecture Pattern
```
┌─────────────────────────────────────────────────────────────┐
│                  Frontend Layer (React)                     │
│              Ports: 5173 (dev), 3000 (prod)                │
└──────────────────────────┬──────────────────────────────────┘
                           │
                    HTTP/REST API
                           │
           ┌───────────────┴───────────────┐
           ▼                               ▼
    ┌─────────────────────┐        ┌──────────────────┐
    │ API Gateway / LB    │        │ Rate Limiting    │
    │ (Port 8080)         │        │ & Monitoring     │
    └──────────┬──────────┘        └──────────────────┘
               │
    ┌──────────┴──────────┬────────────────┬─────────────┐
    │                     │                │             │
    ▼                     ▼                ▼             ▼
┌────────────┐    ┌──────────────┐  ┌─────────┐  ┌────────────┐
│ Main API   │    │ Notification │  │ Audit   │  │ Feedback   │
│ Service    │    │ Service      │  │ Service │  │ Service    │
│ Port 8080  │    │ Port 8081    │  │ Port 8082│  │ Port 8084  │
└─────┬──────┘    └──────┬───────┘  └────┬────┘  └─────┬──────┘
      │                  │               │             │
      └──────────────────┴───────────────┴─────────────┘
                         │
           ┌─────────────┴─────────────┐
           ▼                           ▼
      ┌──────────────┐        ┌─────────────────┐
      │  MongoDB     │        │ External APIs   │
      │  (4 DBs)     │        │ (Email, SMS)    │
      │  Port 27017  │        │                 │
      └──────────────┘        └─────────────────┘
```

---

## 🔧 Service Breakdown

### 1️⃣ Main Backend API Service

**Purpose:** Core business logic, orchestration, and REST API gateway  
**Technology:** Spring Boot 3.3, Spring Data MongoDB, Spring Web  
**Port:** `8080`  
**Database:** MongoDB collection in `return_refund_db`

#### Key Responsibilities
- ✅ Return request creation and management
- ✅ Inspection workflow orchestration
- ✅ Refund approval/rejection logic with idempotency checks
- ✅ Disposition order management
- ✅ Business rule validation
- ✅ Analytics data aggregation
- ✅ Service-to-service orchestration
- ✅ Request routing and authorization

#### Core Endpoints
```
╔════════════════════════════════════════════════════════════╗
║              RETURN MANAGEMENT ENDPOINTS                   ║
╠════════════════════════════════════════════════════════════╣
║ POST   /returns                                            ║
║   → Create new return request                              ║
║   → Body: { customerId, orderId, items[], reason }         ║
║   → Returns: { id, status, createdAt }                     ║
║                                                            ║
║ GET    /returns                                            ║
║   → List all returns (paginated)                           ║
║   → Params: ?status=INITIATED&page=0&size=20              ║
║   → Returns: { content[], totalElements, hasMore }         ║
║                                                            ║
║ GET    /returns/{id}                                       ║
║   → Get return details with full history                   ║
║   → Returns: { id, status, items[], timeline[] }           ║
║                                                            ║
║ PUT    /returns/{id}                                       ║
║   → Update return request                                  ║
║   → Body: { status, reason, notes }                        ║
║   → Returns: { id, status, updatedAt }                     ║
╠════════════════════════════════════════════════════════════╣
║           INSPECTION WORKFLOW ENDPOINTS                    ║
╠════════════════════════════════════════════════════════════╣
║ POST   /returns/{id}/inspect                              ║
║   → Record warehouse inspection                            ║
║   → Body: { condition, notes, inspectorId }                ║
║   → Returns: { inspectionId, status: INSPECTED }           ║
║                                                            ║
║ GET    /returns/{id}/inspection                           ║
║   → Get inspection details                                 ║
║   → Returns: { condition, notes, timestamp }               ║
║                                                            ║
║ PUT    /returns/{id}/inspect                              ║
║   → Update inspection record                               ║
║   → Body: { condition, notes }                             ║
║   → Returns: { inspectionId, status }                      ║
╠════════════════════════════════════════════════════════════╣
║           REFUND DECISION ENDPOINTS                        ║
╠════════════════════════════════════════════════════════════╣
║ POST   /returns/{id}/approve                              ║
║   → Approve refund (idempotent)                            ║
║   → Body: { analystId, notes }                             ║
║   → Returns: { refundId, status: APPROVED, amount }        ║
║                                                            ║
║ POST   /returns/{id}/reject                               ║
║   → Reject refund with reason                              ║
║   → Body: { analystId, reason }                            ║
║   → Returns: { refundId, status: REJECTED, reason }        ║
║                                                            ║
║ GET    /returns/{id}/decision                             ║
║   → Get refund decision details                            ║
║   → Returns: { decision, amount, timestamp }               ║
╠════════════════════════════════════════════════════════════╣
║          DISPOSITION ENDPOINTS                             ║
╠════════════════════════════════════════════════════════════╣
║ POST   /returns/{id}/disposition                          ║
║   → Create disposition order                               ║
║   → Body: { type: RESALE|REFURBISHMENT|DISPOSAL }          ║
║   → Returns: { dispositionId, warehouse }                  ║
║                                                            ║
║ GET    /returns/{id}/disposition                          ║
║   → Get disposition status                                 ║
║   → Returns: { type, warehouse, status }                   ║
╠════════════════════════════════════════════════════════════╣
║           ANALYTICS ENDPOINTS                              ║
╠════════════════════════════════════════════════════════════╣
║ GET    /analytics                                          ║
║   → Get platform KPIs                                      ║
║   → Returns: { totalReturns, approvalRate, avgTime }       ║
║                                                            ║
║ GET    /analytics/dashboard                               ║
║   → Get operations dashboard data                          ║
║   → Returns: { charts, metrics, trends }                   ║
╠════════════════════════════════════════════════════════════╣
║              UTILITY ENDPOINTS                             ║
╠════════════════════════════════════════════════════════════╣
║ GET    /health                                             ║
║   → Service health check (liveness probe)                  ║
║   → Returns: { status: UP|DOWN }                           ║
║                                                            ║
║ GET    /actuator/metrics                                   ║
║   → Prometheus metrics for monitoring                      ║
║   → Returns: Prometheus format                             ║
║                                                            ║
║ GET    /swagger-ui.html                                    ║
║   → Interactive API documentation                          ║
║   → Powered by SpringDoc OpenAPI                           ║
╚════════════════════════════════════════════════════════════╝
```

#### Database Schema (MongoDB: `return_refund_db`)
```javascript
db.returns.insertOne({
  _id: ObjectId("507f1f77bcf86cd799439011"),
  customerId: "CUST-12345",
  orderId: "ORD-67890",
  items: [
    {
      productId: "PROD-111",
      sku: "SKU-001",
      quantity: 1,
      reason: "NOT_AS_DESCRIBED",
      price: 49.99
    }
  ],
  status: "PENDING_INSPECTION",
  timeline: [
    {
      status: "INITIATED",
      timestamp: ISODate("2026-09-01T10:00:00Z"),
      actor: "customer",
      notes: "Return initiated by customer"
    },
    {
      status: "PENDING_INSPECTION",
      timestamp: ISODate("2026-09-01T10:05:00Z"),
      actor: "system",
      notes: "Warehouse notified"
    }
  ],
  inspection: {
    performedBy: "INS-001",
    condition: "UNOPENED",
    notes: "Item in original packaging",
    timestamp: ISODate("2026-09-01T14:00:00Z")
  },
  refund: {
    amount: 49.99,
    approvedBy: "ANA-001",
    decision: "APPROVED",
    reason: "approved",
    timestamp: ISODate("2026-09-01T15:00:00Z")
  },
  disposition: {
    type: "RESALE",
    warehouseLocation: "SHELF-A1-002",
    timestamp: ISODate("2026-09-01T15:05:00Z")
  },
  createdAt: ISODate("2026-09-01T10:00:00Z"),
  updatedAt: ISODate("2026-09-01T15:05:00Z")
})
```

---

### 2️⃣ Notification Service

**Purpose:** Asynchronous event processing and notification delivery  
**Technology:** Spring Boot 3.3, Spring Data MongoDB, RestTemplate  
**Port:** `8081`  
**Database:** MongoDB collection in `notification_db`

#### Key Responsibilities
- 📧 Send email notifications for status changes
- 📱 Send SMS notifications to customers
- 🔄 Process events from main backend
- 📋 Maintain notification delivery history
- 🔁 Implement retry logic for failed deliveries
- ⚙️ Manage customer notification preferences

#### Core Endpoints
```
╔════════════════════════════════════════════════════════════╗
║         NOTIFICATION MANAGEMENT ENDPOINTS                  ║
╠════════════════════════════════════════════════════════════╣
║ GET    /notifications                                     ║
║   → List user notifications                                ║
║   → Params: ?userId=USER123&limit=10                       ║
║   → Returns: { notifications[], unread }                   ║
║                                                            ║
║ GET    /notifications/{id}                                ║
║   → Get notification details                               ║
║   → Returns: { id, type, content, status, timestamp }      ║
║                                                            ║
║ PUT    /notifications/{id}/mark-as-read                   ║
║   → Mark notification as read                              ║
║   → Returns: { id, status: READ }                          ║
║                                                            ║
║ DELETE /notifications/{id}                                ║
║   → Delete notification                                    ║
║   → Returns: { success: true }                             ║
╠════════════════════════════════════════════════════════════╣
║        PREFERENCE MANAGEMENT ENDPOINTS                     ║
╠════════════════════════════════════════════════════════════╣
║ POST   /preferences                                        ║
║   → Set notification preferences                           ║
║   → Body: { userId, channels: [EMAIL, SMS], frequency }    ║
║   → Returns: { preferenceId, updated }                     ║
║                                                            ║
║ GET    /preferences/{userId}                              ║
║   → Get user preferences                                   ║
║   → Returns: { channels[], frequency, optIn }              ║
║                                                            ║
║ PUT    /preferences/{userId}                              ║
║   → Update preferences                                     ║
║   → Body: { channels, frequency }                          ║
║   → Returns: { preferenceId, updated }                     ║
╠════════════════════════════════════════════════════════════╣
║         EVENT PROCESSING ENDPOINTS                         ║
╠════════════════════════════════════════════════════════════╣
║ POST   /events/process                    [Internal]       ║
║   → Process event from main backend                        ║
║   → Body: { eventType, returnId, data }                    ║
║   → Returns: { processed: true }                           ║
║                                                            ║
║ GET    /history/{returnId}                                ║
║   → Get notification history for return                    ║
║   → Returns: { notifications[], timeline }                 ║
║                                                            ║
║ GET    /health                                            ║
║   → Service health check                                   ║
║   → Returns: { status: UP|DOWN }                           ║
╚════════════════════════════════════════════════════════════╝
```

#### Event Types Processed
```javascript
// Notification events triggered by state changes

"RETURN_INITIATED" → Customer receives confirmation
  Body: { returnId, orderId, items[], timestamp }
  
"INSPECTION_SCHEDULED" → Inspector notified of pending inspection
  Body: { returnId, warehouseLocation, customer }
  
"INSPECTION_COMPLETED" → Analyst notified of results
  Body: { returnId, condition, inspectorNotes }
  
"REFUND_APPROVED" → Customer notified of approval
  Body: { returnId, amount, timeline }
  
"REFUND_REJECTED" → Customer notified of rejection
  Body: { returnId, reason, nextSteps }
  
"DISPOSITION_ASSIGNED" → Warehouse staff notified
  Body: { returnId, type, location }
  
"REFUND_PROCESSED" → Customer receives payment confirmation
  Body: { returnId, amount, method, timeline }
```

#### Database Schema (MongoDB: `notification_db`)
```javascript
db.notifications.insertOne({
  _id: ObjectId("507f1f77bcf86cd799439012"),
  returnId: "RET-12345",
  userId: "CUST-12345",
  type: "EMAIL",
  channel: "EMAIL",
  subject: "Return Request Received",
  body: "Your return request RET-12345 has been received.",
  recipient: "customer@example.com",
  status: "DELIVERED",
  createdAt: ISODate("2026-09-01T10:00:00Z"),
  sentAt: ISODate("2026-09-01T10:00:05Z"),
  deliveredAt: ISODate("2026-09-01T10:00:10Z"),
  retryCount: 0,
  error: null,
  metadata: {
    eventType: "RETURN_INITIATED",
    priority: "HIGH"
  }
})
```

---

### 3️⃣ Audit Service

**Purpose:** Immutable compliance audit trail  
**Technology:** Spring Boot 3.3, Spring Data MongoDB  
**Port:** `8082`  
**Database:** MongoDB capped collection in `audit_db`

#### Key Responsibilities
- 📝 Log all CREATE, UPDATE, DELETE operations
- 👤 Record WHO made the change (user ID)
- ⏰ Record WHEN (timestamp)
- 📊 Record WHAT changed (before/after values)
- 🔐 Ensure immutability (write-once semantics)
- 📋 Generate compliance reports
- 🔍 Support audit queries and filtering

#### Core Endpoints
```
╔════════════════════════════════════════════════════════════╗
║             AUDIT LOG ENDPOINTS                            ║
╠════════════════════════════════════════════════════════════╣
║ POST   /audit-logs                   [Internal/Protected]  ║
║   → Create audit log entry (append-only)                   ║
║   → Body: { entityId, action, actor, newValues, oldValues }║
║   → Returns: { logId, timestamp }                          ║
║                                                            ║
║ GET    /audit-logs                                         ║
║   → Query audit logs with filters                          ║
║   → Params: ?entityId=RET-123&action=UPDATE&limit=100      ║
║   → Returns: { logs[], count, hasMore }                    ║
║                                                            ║
║ GET    /audit-logs/{id}                                    ║
║   → Get specific audit entry                               ║
║   → Returns: { id, entity, action, actor, timestamp }      ║
║                                                            ║
║ GET    /audit-logs/entity/{entityId}                       ║
║   → Get all changes for an entity (full history)           ║
║   → Returns: { logs[], totalCount, timeline }              ║
╠════════════════════════════════════════════════════════════╣
║           COMPLIANCE REPORT ENDPOINTS                      ║
╠════════════════════════════════════════════════════════════╣
║ GET    /reports/compliance                                 ║
║   → Generate compliance audit report                       ║
║   → Params: ?startDate=2026-01-01&endDate=2026-12-31       ║
║   → Returns: { report, stats, signatures }                 ║
║                                                            ║
║ GET    /reports/user-activity/{userId}                    ║
║   → Get user activity audit trail                          ║
║   → Returns: { actions[], count, permissions }             ║
║                                                            ║
║ GET    /reports/financial                                  ║
║   → Generate financial audit report (refunds)              ║
║   → Returns: { transactions[], total, reconciliation }     ║
╠════════════════════════════════════════════════════════════╣
║             UTILITY ENDPOINTS                              ║
╠════════════════════════════════════════════════════════════╣
║ GET    /health                                             ║
║   → Service health check                                   ║
║   → Returns: { status: UP|DOWN }                           ║
║                                                            ║
║ POST   /export                                             ║
║   → Export audit logs to file                              ║
║   → Params: ?format=CSV|JSON&dateRange=LAST_MONTH          ║
║   → Returns: File download                                 ║
╚════════════════════════════════════════════════════════════╝
```

#### Audit Log Entry Structure
```javascript
db.audit_logs.insertOne({
  _id: ObjectId("507f1f77bcf86cd799439013"),
  entityId: "RET-12345",
  entityType: "RETURN",
  action: "UPDATE",
  actor: {
    userId: "INS-001",
    role: "INSPECTOR",
    name: "John Doe"
  },
  timestamp: ISODate("2026-09-01T14:00:00Z"),
  oldValues: {
    status: "PENDING_INSPECTION",
    inspection: null
  },
  newValues: {
    status: "INSPECTED",
    inspection: {
      performedBy: "INS-001",
      condition: "UNOPENED",
      notes: "Item in original packaging"
    }
  },
  changeDescription: "Inspection completed - Item condition marked as UNOPENED",
  ipAddress: "192.168.1.100",
  userAgent: "Mozilla/5.0...",
  severity: "HIGH"  // HIGH/MEDIUM/LOW for financial/critical changes
})
```

#### Compliance Use Cases
- ✅ SOX Compliance: Track all financial decisions
- ✅ PCI-DSS: Audit customer data access
- ✅ GDPR: Data modification audit trail
- ✅ Regulatory Reporting: Generate audit reports
- ✅ Dispute Resolution: Prove state at any point in time
- ✅ Fraud Detection: Identify suspicious patterns

---

### 4️⃣ Feedback Service

**Purpose:** Customer satisfaction collection and analytics  
**Technology:** Spring Boot 3.3, Spring Data MongoDB  
**Port:** `8084`  
**Database:** MongoDB collection in `capsule_feedback`

#### Key Responsibilities
- ⭐ Collect customer ratings (1-5 stars)
- 💬 Store customer comments and feedback
- 📊 Aggregate satisfaction metrics
- 🎯 Analyze feedback sentiment
- 📈 Display on operations dashboard
- 🔍 Support feedback search and filtering

#### Core Endpoints
```
╔════════════════════════════════════════════════════════════╗
║           FEEDBACK SUBMISSION ENDPOINTS                    ║
╠════════════════════════════════════════════════════════════╣
║ POST   /feedback                                           ║
║   → Submit new feedback                                    ║
║   → Body: { returnId, customerId, rating, comment }        ║
║   → Returns: { feedbackId, timestamp }                     ║
║                                                            ║
║ GET    /feedback/{id}                                      ║
║   → Get specific feedback                                  ║
║   → Returns: { id, rating, comment, sentiment, responses }║
║                                                            ║
║ PUT    /feedback/{id}                                      ║
║   → Update feedback                                        ║
║   → Body: { rating, comment }                              ║
║   → Returns: { id, updated }                               ║
║                                                            ║
║ POST   /feedback/{id}/respond                             ║
║   → Respond to customer feedback                           ║
║   → Body: { operatorId, response }                         ║
║   → Returns: { responseId, timestamp }                     ║
╠════════════════════════════════════════════════════════════╣
║          RATING ANALYTICS ENDPOINTS                        ║
╠════════════════════════════════════════════════════════════╣
║ GET    /ratings/summary                                    ║
║   → Get overall rating summary                             ║
║   → Returns: { avgRating, distribution, count }            ║
║                                                            ║
║ GET    /ratings/trend                                      ║
║   → Get rating trends over time                            ║
║   → Params: ?period=WEEKLY|MONTHLY&days=30                 ║
║   → Returns: { trend[], avgByDay }                         ║
║                                                            ║
║ GET    /sentiment                                          ║
║   → Get sentiment analysis                                 ║
║   → Returns: { positive%, neutral%, negative% }            ║
║                                                            ║
║ GET    /feedback/search                                    ║
║   → Search feedback by keyword                             ║
║   → Params: ?query=defective&rating=1-2                    ║
║   → Returns: { results[], count }                          ║
╠════════════════════════════════════════════════════════════╣
║           COMMENT ENDPOINTS                                ║
╠════════════════════════════════════════════════════════════╣
║ POST   /feedback/{id}/comments                            ║
║   → Add comment to feedback                                ║
║   → Body: { authorId, text }                               ║
║   → Returns: { commentId, timestamp }                      ║
║                                                            ║
║ GET    /feedback/{id}/comments                            ║
║   → Get all comments for feedback                          ║
║   → Returns: { comments[], count }                         ║
║                                                            ║
║ DELETE /feedback/{id}/comments/{commentId}                ║
║   → Delete comment (soft delete)                           ║
║   → Returns: { success: true }                             ║
╠════════════════════════════════════════════════════════════╣
║             UTILITY ENDPOINTS                              ║
╠════════════════════════════════════════════════════════════╣
║ GET    /health                                             ║
║   → Service health check                                   ║
║   → Returns: { status: UP|DOWN }                           ║
╚════════════════════════════════════════════════════════════╝
```

#### Database Schema (MongoDB: `capsule_feedback`)
```javascript
db.feedback.insertOne({
  _id: ObjectId("507f1f77bcf86cd799439014"),
  returnId: "RET-12345",
  customerId: "CUST-12345",
  rating: 4,
  comment: "Fast process, but shipping was delayed",
  sentiment: "POSITIVE",  // Auto-analyzed
  submittedAt: ISODate("2026-09-02T10:00:00Z"),
  respondedAt: ISODate("2026-09-02T15:00:00Z"),
  response: {
    respondedBy: "OPS-001",
    operatorName: "Jane Smith",
    text: "Thank you for your feedback! We're working on shipping improvements."
  },
  tags: ["SHIPPING", "SPEED"],
  helpful: 12,  // Upvote count
  comments: [
    {
      _id: ObjectId(),
      authorId: "OPS-002",
      text: "Added to improvement backlog",
      timestamp: ISODate("2026-09-02T16:00:00Z")
    }
  ]
})
```

---

## 🔄 Communication Patterns

### Synchronous Communication (Direct HTTP)
Used for immediate responses and status queries:

```
Frontend → Backend (REST API)
Backend → Audit Service (Append audit log)
Backend → Feedback Service (Query ratings)
Analyst → Backend (Approve/Reject refund)
```

### Asynchronous Communication (Event-Driven)
Used for non-blocking operations:

```
Backend → Notification Service (Event queue)
Notification Service → Email/SMS providers
Audit Service → Log storage (eventual consistency)
```

### Service-to-Service Communication
```
Backend (8080)
  ├─→ POST http://localhost:8081/notifications (notify)
  ├─→ POST http://localhost:8082/audit-logs (audit)
  └─→ GET http://localhost:8084/feedback/{returnId} (read feedback)

Notification Service (8081)
  └─→ POST http://localhost:8080/returns/notify-status (status update)

Audit Service (8082)
  └─→ No outbound calls (write-only)

Feedback Service (8084)
  └─→ GET http://localhost:8080/returns/{returnId} (validate return)
```

---

## 🔌 Port Configuration

| Service | Port | Host | Purpose |
|---------|------|------|---------|
| Frontend (React/Vite) | 5173 | localhost | Development UI |
| Main Backend | 8080 | localhost | Primary REST API |
| Notification Service | 8081 | localhost | Event processing |
| Audit Service | 8082 | localhost | Compliance logging |
| Feedback Service | 8084 | localhost | Customer ratings |
| MongoDB | 27017 | localhost | Persistent storage |
| MongoDB Express (optional) | 8081 | localhost | Database UI |

### Environment Variables
```bash
# Backend Configuration
SPRING_DATA_MONGODB_URI=mongodb://localhost:27017/return_refund_db
NOTIFICATION_SERVICE_URL=http://localhost:8081/api/notifications
AUDIT_SERVICE_URL=http://localhost:8082/api/audit-logs
ANALYTICS_SERVICE_URL=http://localhost:8083/api/analytics

# Frontend Configuration
REACT_APP_API_BASE_URL=http://localhost:8080
REACT_APP_TIMEOUT=30000

# Notification Service
NOTIFICATION_SERVICE_URL=http://localhost:8081
EMAIL_SERVICE_API_KEY=xxx
SMS_PROVIDER_KEY=yyy
```

---

## 📊 Data Flow Examples

### Example 1: Complete Return Lifecycle

```
1. CUSTOMER INITIATES RETURN
   Customer (UI) → POST /returns
   ↓
   Backend validates: order exists, within return window
   ↓
   Backend saves return to MongoDB
   ↓
   Backend posts to Audit Service (log creation)
   ↓
   Backend posts to Notification Service (send confirmation email)
   ↓
   Frontend shows confirmation to customer

2. INSPECTOR INSPECTS ITEM
   Inspector (UI) → POST /returns/{id}/inspect
   ↓
   Backend validates: inspection required
   ↓
   Backend updates status to INSPECTED
   ↓
   Backend posts to Audit Service (log update)
   ↓
   Backend posts to Notification Service (notify analyst)
   ↓
   Frontend shows inspection recorded

3. ANALYST APPROVES REFUND
   Analyst (UI) → POST /returns/{id}/approve
   ↓
   Backend checks idempotency (prevent double refund)
   ↓
   Backend updates status to APPROVED
   ↓
   Backend posts to Audit Service (financial log)
   ↓
   Backend posts to Notification Service (confirm to customer)
   ↓
   Frontend shows approval with refund amount

4. CUSTOMER SUBMITS FEEDBACK
   Customer (UI) → POST /feedback
   ↓
   Feedback Service stores rating & comment
   ↓
   Feedback Service analyzes sentiment
   ↓
   Backend queries /feedback/{returnId} for dashboard
   ↓
   Operations Dashboard displays rating
```

### Example 2: Concurrent Return Processing

```
Time    Customer A              Customer B              Backend
----    ----------              ----------              -------
T0      POST /returns           POST /returns           
        (Concurrent)            (Concurrent)
                                                        → validates A
                                                        → validates B
T1                                                      → saves A
                                                        → saves B
T2                                                      → audit logs both
                                                        → notify both
T3      <- 201 Created                                  
                                <- 201 Created
```

---

## 🔗 Service Dependencies

### Dependency Graph
```
Frontend
  ├─ depends on → Backend (8080)
  
Backend
  ├─ depends on → MongoDB
  ├─ calls → Notification Service (8081)
  ├─ calls → Audit Service (8082)
  └─ calls → Feedback Service (8084)

Notification Service
  ├─ depends on → MongoDB
  ├─ calls → Email Provider (external)
  └─ calls → SMS Provider (external)

Audit Service
  ├─ depends on → MongoDB
  └─ no outbound calls (write-only)

Feedback Service
  ├─ depends on → MongoDB
  ├─ calls → Backend (for validation)
  └─ no external dependencies
```

### Startup Order
```
1. Start MongoDB (port 27017)
2. Start Backend (port 8080)
3. Start Notification Service (port 8081)
4. Start Audit Service (port 8082)
5. Start Feedback Service (port 8084)
6. Start Frontend (port 5173)
```

### Health Check Endpoints
```bash
# Check each service status
curl http://localhost:8080/health
curl http://localhost:8081/health
curl http://localhost:8082/health
curl http://localhost:8084/health

# Get detailed metrics
curl http://localhost:8080/actuator/metrics
curl http://localhost:8081/actuator/metrics
```

---

## 🚀 Deployment & Scaling

### Docker Deployment
```dockerfile
# Backend Service Dockerfile
FROM openjdk:17-slim
COPY backend/target/return-refund-backend-0.0.1-SNAPSHOT.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=10s \
  CMD curl -f http://localhost:8080/health || exit 1
```

### Kubernetes Deployment
```yaml
apiVersion: v1
kind: Service
metadata:
  name: backend-service
spec:
  selector:
    app: backend
  ports:
    - port: 8080
      targetPort: 8080
  type: LoadBalancer
---
apiVersion: apps/v1
kind: Deployment
metadata:
  name: backend-deployment
spec:
  replicas: 3  # Horizontal scaling
  selector:
    matchLabels:
      app: backend
  template:
    metadata:
      labels:
        app: backend
    spec:
      containers:
      - name: backend
        image: return-refund-backend:latest
        ports:
        - containerPort: 8080
        livenessProbe:
          httpGet:
            path: /health
            port: 8080
          initialDelaySeconds: 30
          periodSeconds: 10
        readinessProbe:
          httpGet:
            path: /health/readiness
            port: 8080
          initialDelaySeconds: 20
          periodSeconds: 5
```

### Scaling Strategies
| Component | Strategy | Tools |
|-----------|----------|-------|
| Frontend | CDN + Static hosting | CloudFlare, AWS S3 + CloudFront |
| Backend | Horizontal scaling | Kubernetes, Load Balancer |
| Microservices | Container orchestration | Docker Swarm, Kubernetes |
| Database | Sharding + Replication | MongoDB Atlas, Percona Server |
| Cache | Distributed cache | Redis, Memcached |

---

## 📖 Additional Resources

- [Architecture Diagram](./ARCHITECTURE.md)
- [API Swagger Documentation](http://localhost:8080/swagger-ui.html)
- [Docker Compose Setup](./docker-compose.yml)
- [Implementation Roadmap](./docs/IMPLEMENTATION_ROADMAP.md)
- [Project Assessment](./docs/PROJECT_ASSESSMENT_REPORT.md)
