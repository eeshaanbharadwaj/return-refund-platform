# Return & Refund Platform - MongoDB-Only Local Requirements

This project uses a **single database** local stack:

- **MongoDB Community Edition** for all persisted return, refund, and audit data

## 1. Architecture Overview

The application architecture is aligned to a MongoDB-only persistence model:

- **Frontend:** React + TypeScript + Vite
- **Backend API:** Java + Spring Boot + Maven
- **Integration service:** Node.js + Express
- **Database:** MongoDB Community Edition only

All core return lifecycle records, refund decisions, and audit timeline events are stored in MongoDB. There is no MySQL or H2 database in the local architecture or deployment fEnhanced Short Prompt:

Update @file:req.md to use MongoDB Community as the only database. Remove all H2 and MySQL configurations, dependencies, schemas, setup instructions, and references. Ensure the requirements, architecture, setup, and deployment sections are fully aligned with MongoDB-only usage. After updating the document, ask me if we can proceed with Phase 5.low.

## 2. Install Requirements

### MongoDB Community Edition

1. Install MongoDB Community Edition for Windows.
2. Start the MongoDB service or run `mongod` manually.
3. Confirm MongoDB is running:

```powershell
mongosh --eval "db.runCommand({ ping: 1 })"
```

Expected output includes `ok: 1`.

## 3. Local Database Configuration

Use a single MongoDB database for the application, for example:

```powershell
$env:SPRING_DATA_MONGODB_URI='mongodb://localhost:27017/return_refund_db'
```

This value should be used by the Spring Boot backend for all persistence operations.

## 4. Backend Environment Variables

Set these before running the backend (or configure them in your run configuration):

```powershell
$env:SPRING_DATA_MONGODB_URI='mongodb://localhost:27017/return_refund_db'
```

If the app uses additional settings, keep them MongoDB-focused only. Remove all MySQL/H2 datasource variables and related references from local setup and deployment configuration.

## 5. Run Locally

### Terminal 1 (Backend)

```powershell
cd backend
mvn spring-boot:run
```

### Terminal 2 (Express API)

```powershell
cd express-api
npm install
npm start
```

### Terminal 3 (Frontend)

```powershell
cd frontend
npm install
npm run dev
```

## 6. API Checks for Phase 3

1. Create return:
	- `POST http://localhost:3000/api/returns`
2. Update status:
	- `PUT http://localhost:3000/api/returns/{id}/status`
3. Read return timeline/audit events:
	- `GET http://localhost:8080/api/returns/{id}/events`

If MongoDB is running, the return events endpoint returns the lifecycle timeline stored in MongoDB.

## 7. What Changed in Phase 3

- MongoDB is the only persistent database for the platform.
- The application stores return lifecycle records, audit events, and operational state in MongoDB.
- The event/timeline API is backed by MongoDB document storage.
- New backend endpoint added:
  - `GET /api/returns/{id}/events`

## 8. Data Model and Persistence Expectations

The MongoDB-only model should store the following data in the application database:

- Return requests
- Return items and statuses
- Inspection outcomes
- Refund records and callback events
- Disposition decisions
- Timeline/audit events for operations and debugging

This keeps all transactional and operational data in one database while still supporting structured event tracking and traceability.

## 9. Phase 4 - Live role dashboards (Inspector, Analyst, Operations)

The remaining role dashboards use live backend endpoints backed by MongoDB records instead of mock files.

### Frontend runtime API base

Set this environment variable before running the frontend:

```powershell
$env:VITE_RETURNS_API_BASE_URL='http://localhost:8081/api/returns'
```

If the backend runs on port 8080, use that instead.

### Backend endpoints used by frontend

- `GET /api/returns/inspection-queue`
- `PUT /api/returns/{id}/inspection`
- `GET /api/returns/analyst/dashboard`
- `PUT /api/returns/{id}/decision`
- `GET /api/returns/operations/analytics`

These endpoints must read and write from MongoDB-backed collections rather than any SQL or in-memory store.

### Manual test flow (beginner-friendly)

1. Start MongoDB.
2. Start backend.
3. Start frontend.
4. Open the app and choose the Inspector role:
	- Open one item and save an inspection.
5. Switch to the Analyst role:
	- Verify the inspected item appears in pending approvals.
	- Approve or reject it.
6. Switch to the Operations role:
	- Verify KPIs and charts load from live backend data.

### Expected results

- Inspector actions persist in MongoDB.
- Analyst queue and reconciliation update from backend state.
- Operations analytics are computed from MongoDB records, not static mocks.

## 10. Deployment and Environment Alignment

For any local or deployment environment, the application must use MongoDB as the only persistent data store.

Required deployment principles:

- No MySQL or H2 configuration in environment files, Docker Compose setup, or app config.
- Use MongoDB as the single source of truth for returns, refunds, and audit data.
- Keep database connection details externalized and environment-driven.
- Ensure health checks and service startup checks validate MongoDB connectivity.

## 11. Required Cleanup Checklist

Before proceeding with Phase 5, ensure the following are removed or updated:

- All MySQL installation instructions
- All H2 configuration references
- Any MySQL datasource environment variables
- Any H2 local fallback configuration
- Any SQL schema or database creation scripts tied to MySQL
- Any deployment or environment guidance that assumes a dual-database setup

## 12. Final State

The local and deployment setup for this project must consistently reflect a **MongoDB-only architecture**. MongoDB Community Edition is the only database used for persistent application data, timeline/audit events, and operational records.
