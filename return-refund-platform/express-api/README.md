# Return & Refund Platform — Express API

Node.js + Express REST API for the Return & Refund capsule project. Runs standalone with in-memory data or proxies to the Spring Boot + H2 backend.

---

## Quick Start

```bash
npm install
npm start
```

Server starts at **http://localhost:3000**.

---

## Folder Structure

```
express-api/
├── server.js
├── package.json
├── routes/returnRoutes.js
├── controllers/returnController.js
├── services/
│   ├── returnService.js
│   └── springBootClient.js
├── middleware/
│   ├── requestLogger.js
│   └── errorHandler.js
├── config/config.js
├── data/inMemoryStore.js
├── constants/returnStages.js
└── utils/validation.js
```

---

## Proxy Mode

Copy `.env.example` to `.env` and set:

```
USE_SPRING_BOOT=true
SPRING_BOOT_URL=http://localhost:8080
```

Start Spring Boot first (`cd ../backend && mvn spring-boot:run`), then `npm start`.

---

Full API docs and sample JSON: [docs/README.md](../docs/README.md)
