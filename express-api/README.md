# Return & Refund Platform - Express API

This Express service is an optional integration layer for the project. It may be used for demo or middleware scenarios, while the primary persistence and business logic remain in the Spring Boot backend with MongoDB Community Edition.

---

## Purpose

- expose a lightweight Node.js API surface
- assist with demo scenarios
- coordinate optional HTTP-based interactions with the Spring Boot backend

The application data itself is stored in MongoDB, not in the in-memory Express store.

---

## Quick Start

```bash
npm install
npm start
```

Server starts at:

```text
http://localhost:3000
```

---

## Folder Structure

```text
express-api/
├── server.js
├── package.json
├── routes/
│   └── returnRoutes.js
├── controllers/
│   └── returnController.js
├── services/
│   ├── returnService.js
│   └── springBootClient.js
├── middleware/
│   ├── requestLogger.js
│   └── errorHandler.js
├── config/
│   └── config.js
├── data/
│   └── inMemoryStore.js
├── constants/
│   └── returnStages.js
├── utils/
│   └── validation.js
└── README.md
```

---

## MongoDB-Only Architecture

The primary system uses MongoDB Community Edition. If this Express API is used, it should act as a complementary layer that forwards requests to the Spring Boot API, rather than maintaining its own database as the system of record.

For local configuration, the Spring Boot backend expects:

```powershell
$env:SPRING_DATA_MONGODB_URI='mongodb://localhost:27017/return_refund_db'
```

---

## Optional Proxy Configuration

If you want the Express API to proxy to the Spring Boot backend:

```bash
cd ../backend
mvn spring-boot:run
```

Then in the Express service:

```bash
cd express-api
npm install
npm start
```

The app can then call the backend on:

```text
http://localhost:8080
```

---

## Related Documentation

- [docs/README.md](../docs/README.md)
- [backend/README.md](../backend/README.md)
