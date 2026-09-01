# CAP-19 Return & Refund Platform

A centralized e-commerce after-sales management platform that streamlines the end-to-end return lifecycle—from initial customer request and warehouse inspection to refund decisioning, disposition, and audit logging.

---

## 📌 Business Context & Problem Statement

Managing e-commerce product returns is complex and error-prone when handled across disconnected tools. Common operational challenges include:
- **Duplicate & Conflicting Actions**: Risk of duplicate refund disbursements and conflicting item status updates.
- **Lack of Process Visibility**: Disconnect between warehouse receipt, condition inspection, and refund authorization.
- **Audit & Compliance Gaps**: Absence of an immutable history for financial and disposition decisions.

The **Return & Refund Platform** addresses these challenges by offering a unified system with role-based workflows for Customers, Warehouse Inspectors, Refund Analysts, and Operations Managers, backed by automated validations and audit trails.

---

## ✨ Key Features

- **Customer Self-Service**: Initiate return requests, select return reasons, and track status in real time.
- **Warehouse Inspection Queue**: Record item condition assessments (unopened, defective, damaged) and verify returned physical goods.
- **Refund Analyst Decisioning**: Review inspected returns, approve or reject refunds, and prevent duplicate payouts with idempotent checks.
- **Inventory Disposition**: Route inspected items to resale, refurbishment, or disposal.
- **Operations Dashboard & Analytics**: Monitor return backlogs, approval rates, average processing times, and system metrics.
- **Traceable Audit Log**: Maintain an append-only audit trail of state changes, inspection outcomes, and financial approvals.
- **Customer Feedback System**: Allow customers to submit 1-5 star ratings and comments after refund completion, displayed on Operations Dashboard with analytics.

---

## 🏗️ Architecture & Tech Stack

### High-Level Architecture

```text
┌─────────────────────────────────────────────────────────┐
│                   React Frontend UI                     │
│    (Customer / Inspector / Analyst / Operations Views)   │
└────────────────────────────┬────────────────────────────┘
                             │ HTTP / REST
                             ▼
┌─────────────────────────────────────────────────────────┐
│                 Spring Boot REST API                    │
│   (Validation, Business Logic, Audit Trail, Metrics)    │
└──────────────┬───────────────────────────┬──────────────┘
               │                           │
               ▼                           ▼
┌────────────────────────────┐ ┌──────────────────────────┐
│ MongoDB Community Edition  │ │ Express API (Optional)   │
│ (Persistent Data & Audits) │ │ (Middleware/Proxy Demo)  │
└────────────────────────────┘ └──────────────────────────┘
```

### Technology Stack

| Layer | Technologies |
|---|---|
| **Frontend** | React 19, TypeScript, Vite, TailwindCSS, Recharts, React Router |
| **Primary Backend** | Java 17, Spring Boot 3.3, Spring Data MongoDB, SpringDoc OpenAPI (Swagger), Actuator |
| **Database** | MongoDB Community Edition |
| **Optional Middleware** | Node.js, Express |
| **Containerization** | Docker, Docker Compose |

---

## 📁 Repository Structure

```text
.
├── backend/          # Java Spring Boot REST API & MongoDB persistence layer
├── frontend/         # React + TypeScript SPA with role-based dashboards
├── audit-service/    # Centralized Audit Microservice
├── notification-service/ # Notification Microservice
├── feedback-service/ # Customer Feedback Microservice
├── express-api/      # Optional Node.js Express service (mock/proxy/middleware)
├── docs/             # Requirements documents (BRD, FRD, User Stories, Architecture)
├── docker-compose.yml# Container orchestration configuration
└── README.md         # Main project documentation
```

---

## ⚙️ Prerequisites

Ensure the following tools are installed locally:
- **Node.js**: v18.0 or higher (`npm` v9+)
- **Java Development Kit (JDK)**: Java 17+
- **Apache Maven**: v3.8+
- **MongoDB**: MongoDB Community Edition (v6.0+ or v7.0+) running on port `27017`
- *(Optional)* **Docker & Docker Compose**

---

## 🚀 Getting Started (Local Setup)

### 1. Start MongoDB
Ensure MongoDB is running locally on the default port (`27017`):
```bash
# Verify MongoDB connectivity
mongosh --eval "db.runCommand({ ping: 1 })"
```

### 2. Start the Backend API (Spring Boot)
```bash
cd backend
mvn clean spring-boot:run
```
- **Base URL**: `http://localhost:8080`
- **Swagger / OpenAPI Documentation**: `http://localhost:8080/swagger-ui.html`
- **Health Endpoint**: `http://localhost:8080/actuator/health`

### 3. Start the Frontend Application
In a new terminal:
```bash
cd frontend
npm install
npm run dev
```
- **Application URL**: `http://localhost:5173`

### 4. (Optional) Start the Express Service
If working with the lightweight Express middleware/demo mode:
```bash
cd express-api
npm install
npm start
```
- **Express Base URL**: `http://localhost:3000`

### 5. Start the Feedback Service
```bash
cd feedback-service
mvn clean spring-boot:run
```
- **Feedback Service Base URL**: `http://localhost:8084`
- **Swagger / OpenAPI Documentation**: `http://localhost:8084/swagger-ui.html`
- **Health Endpoint**: `http://localhost:8084/actuator/health`

---

## 🔌 API & Database Overview

### High-Level API Summary

| Endpoint | Method | Purpose |
|---|---|---|
| `/api/returns` | `POST` | Create a new return request |
| `/api/returns` | `GET` | Retrieve return requests (with optional status filters) |
| `/api/returns/{id}` | `GET` | Fetch details of a specific return request |
| `/api/returns/{id}/status` | `PUT` | Update the lifecycle stage of a return |
| `/api/returns/{id}/inspection` | `PUT` | Submit warehouse inspection results and item condition |
| `/api/returns/{id}/decision` | `PUT` | Record refund approval or rejection decision |
| `/api/returns/inspection-queue` | `GET` | Fetch items awaiting warehouse physical inspection |
| `/api/returns/analyst/dashboard`| `GET` | Fetch metrics and pending cases for refund analysts |
| `/api/returns/operations/analytics` | `GET` | Fetch operational KPIs and stage breakdowns |

### Database Collections

- **`return_requests`**: Stores core return entities, including item details, stage, customer info, inspection findings, and disposition status.
- **`return_audit_events`**: Stores chronological, immutable event logs for every state transition, user action, and approval decision.

---

## 📋 Assumptions & Limitations

### Assumptions
- Designed for an internal enterprise operations context where authenticated internal personas (Inspector, Analyst, Ops) manage lifecycle transitions.
- External payment gateway responses and logistics provider handoffs are simulated via mock services for consistent review and testing.

### Limitations
- **External Integrations**: Live payment provider settlement (e.g., Stripe, PayPal) and real-time shipping carrier tracking (e.g., FedEx, UPS) are not integrated in the current release.
- **Authentication**: Uses role-based navigation and lightweight session profiles rather than enterprise SSO/OAuth2 federation.

---
