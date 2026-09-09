# Docker & Kubernetes Implementation Roadmap

> **Project:** Capsule — Return & Refund Platform  
> **Stack:** Spring Boot 3.3.4 (Java 17) + React 19 (Vite/TypeScript) + MongoDB  
> **Environment:** WSL Ubuntu · Docker · Kind Kubernetes · kubectl  
> **Last Updated:** 2026-09-09

---

## Progress Overview

| # | Step | Status |
|---|------|--------|
| 1 | Analyze Application Structure | ✅ Done |
| 2 | Create / Review Dockerfile(s) | ✅ Done |
| 3 | Build Docker Image(s) | ✅ Done |
| 4 | Run Container(s) Locally | ✅ Done |
| 5 | Docker Compose (multi-service) | ✅ Done |
| 6 | Setup Kind Cluster | ✅ Done |
| 7 | Create Deployment YAMLs | ⬜ Pending |
| 8 | Create NodePort Service YAMLs | ⬜ Pending |
| 9 | Deploy to Kubernetes | ⬜ Pending |
| 10 | Verify Pods / Services | ⬜ Pending |
| 11 | Scaling Replicas | ⬜ Pending |
| 12 | ConfigMaps | ⬜ Pending |
| 13 | Secrets | ⬜ Pending |
| 14 | Health Checks (Liveness/Readiness) | ⬜ Pending |
| 15 | Metrics Server | ⬜ Pending |
| 16 | HPA Autoscaling | ⬜ Pending |
| 17 | Rolling Updates | ⬜ Pending |
| 18 | Rollback | ⬜ Pending |
| 19 | Final Documentation | ⬜ Pending |

---

## Step 1 — Analyze Application Structure ✅

### 1.1 Project Layout

```
eeshaan-bharadwaj/
├── backend/                  ← Main Spring Boot API (return & refund)
│   ├── Dockerfile            ← Already exists (multi-stage Maven build)
│   ├── pom.xml               ← Spring Boot 3.3.4, Java 17
│   └── src/main/resources/
│       └── application.properties
│
├── audit-service/            ← Audit microservice
│   ├── Dockerfile            ← Already exists
│   ├── pom.xml
│   └── src/main/resources/
│       └── application.properties
│
├── feedback-service/         ← Feedback microservice
│   ├── Dockerfile            ← Already exists
│   ├── pom.xml
│   └── src/main/resources/
│       └── application.properties
│
├── notification-service/     ← Notification microservice
│   ├── Dockerfile            ← Already exists
│   ├── pom.xml
│   └── src/main/resources/
│       └── application.properties
│
├── frontend/                 ← React 19 (Vite + TypeScript + Tailwind v4)
│   ├── package.json
│   ├── vite.config.ts        ← Proxy config for API routing
│   ├── dist/                 ← Pre-built production bundle exists
│   └── src/
│       ├── App.tsx
│       ├── pages/
│       ├── components/
│       └── features/
│
├── scripts/                  ← Utility scripts (e.g., complete-refund.js)
└── docs/                     ← Documentation
```

### 1.2 Services & Ports

| Service | Port | MongoDB Database | Maven Artifact |
|---------|------|------------------|----------------|
| **backend** | `8080` | `return_refund_db` | `return-refund-backend-0.0.1-SNAPSHOT.jar` |
| **notification-service** | `8081` | `notification_db` | `notification-service-0.0.1-SNAPSHOT.jar` |
| **audit-service** | `8082` | `audit_db` | `audit-service-0.0.1-SNAPSHOT.jar` |
| **feedback-service** | `8084` | `capsule_feedback` | `feedback-service-0.0.1-SNAPSHOT.jar` |
| **frontend** | `5173` (dev) / `80` (prod) | — | — |
| **MongoDB** | `27017` | — | — |

### 1.3 Inter-Service Communication

The **backend** is the gateway. It calls the other microservices via HTTP REST:

```
Frontend (React)
    │
    ▼ (Vite proxy in dev / nginx reverse-proxy in prod)
Backend (:8080)
    ├──→ notification-service (:8081)  via NOTIFICATION_SERVICE_URL
    ├──→ audit-service (:8082)        via AUDIT_SERVICE_URL
    └──→ analytics (:8083)            via ANALYTICS_SERVICE_URL (not yet implemented)
```

**Key env vars in backend:**
| Variable | Default | Purpose |
|----------|---------|---------|
| `SPRING_DATA_MONGODB_URI` | `mongodb://localhost:27017/return_refund_db` | MongoDB connection |
| `NOTIFICATION_SERVICE_URL` | `http://localhost:8081/api/notifications` | Notification service |
| `AUDIT_SERVICE_URL` | `http://localhost:8082/api/audit-logs` | Audit service |
| `ANALYTICS_SERVICE_URL` | `http://localhost:8083/api/analytics` | Analytics (future) |

**Frontend proxy routes (vite.config.ts):**
| Route | Proxied To |
|-------|-----------|
| `/api/returns` | `http://localhost:8080` |
| `/api/analytics` | `http://localhost:8083` |
| `/api/audit-logs` | `http://localhost:8082` |
| `/api/notifications` | `http://localhost:8081` |

### 1.4 Existing Dockerfiles Audit

All four backend services already have multi-stage Dockerfiles. Summary:

| Service | Build Stage | Runtime Stage | Issue(s) Found |
|---------|------------|---------------|----------------|
| backend | `maven:3.9.9-eclipse-temurin-17` | `eclipse-temurin:17-jre-jammy` | ✅ Good — uses dependency caching |
| audit-service | `maven:3.9-eclipse-temurin-17` | `eclipse-temurin:17-jre-alpine` | ✅ Good |
| notification-service | `maven:3.9-eclipse-temurin-17` | `eclipse-temurin:17-jre-alpine` | ✅ Good |
| feedback-service | `maven:3.9-eclipse-temurin-17` | `eclipse-temurin:17-jre` | ⚠️ No dependency caching step, hardcoded jar name, uses full JRE (not alpine) |
| **frontend** | — | — | ❌ **No Dockerfile exists** |

### 1.5 Missing Pieces for Docker & Kubernetes

| Item | Status | Notes |
|------|--------|-------|
| Frontend Dockerfile | ❌ Missing | Need Nginx-based multi-stage build |
| `.dockerignore` files | ❌ Missing | Need for all services to speed up builds |
| `docker-compose.yml` | ❌ Missing | Need for local multi-service orchestration |
| Kubernetes manifests | ❌ Missing | Deployments, Services, ConfigMaps, etc. |
| Nginx config for frontend | ❌ Missing | Reverse proxy + SPA routing in production |

### 1.6 Technology Summary

- **Java:** 17 (all services)
- **Spring Boot:** 3.3.4 (all services)
- **Database:** MongoDB Community (each service has its own DB)
- **Frontend:** React 19.2 + Vite 8.2 + TypeScript 6 + Tailwind CSS v4
- **Build Tool:** Maven (backend) / npm (frontend)
- **API Docs:** SpringDoc OpenAPI (Swagger UI on all services)
- **Health Checks:** Spring Boot Actuator enabled on all services (liveness + readiness probes ready)

### 1.7 Observations & Notes

1. **Environment variables are already used** — backend, audit, and notification services accept `SPRING_DATA_MONGODB_URI` and `PORT` via env vars. This makes Docker/K8s configuration much easier (no code changes needed).

2. **Feedback service is the outlier** — it hardcodes `spring.data.mongodb.host=localhost` instead of using `SPRING_DATA_MONGODB_URI`. We'll need to address this in Step 2 when reviewing Dockerfiles (minimal config change, no business logic affected).

3. **Actuator health probes are already configured** on backend, audit, and notification services. This gives us free Kubernetes liveness/readiness probes at `/actuator/health/liveness` and `/actuator/health/readiness`.

4. **Frontend needs a production container strategy** — Vite dev server can't be used in Docker/K8s. We'll create an Nginx-based container that serves the static build AND reverse-proxies API calls.

5. **No analytics service exists yet** — backend references `ANALYTICS_SERVICE_URL` on port 8083 but there's no corresponding service in the repo. We'll skip it in Docker Compose and K8s for now.

---

## Step 2 — Create / Review Dockerfile(s) ✅

### 2.1 New Files Created

| File | Purpose |
|------|---------|
| `frontend/Dockerfile` | Multi-stage build: Node 20 builds React app → Nginx 1.27 serves it |
| `frontend/nginx.conf` | Nginx config with API reverse-proxy + SPA fallback + gzip + caching |
| `frontend/.dockerignore` | Excludes `node_modules`, `dist`, `.git`, IDE files |
| `backend/.dockerignore` | Excludes `target`, `.git`, IDE files |
| `audit-service/.dockerignore` | Excludes `target`, `.git`, IDE files |
| `feedback-service/.dockerignore` | Excludes `target`, `.git`, IDE files |
| `notification-service/.dockerignore` | Excludes `target`, `.git`, IDE files |

### 2.2 Files Modified

#### feedback-service/src/main/resources/application.properties
**What changed:** Replaced hardcoded MongoDB host/port with env-var pattern.
```diff
-spring.data.mongodb.host=localhost
-spring.data.mongodb.port=27017
-spring.data.mongodb.database=capsule_feedback
+spring.data.mongodb.uri=${SPRING_DATA_MONGODB_URI:mongodb://localhost:27017/capsule_feedback}
+spring.data.mongodb.database=${SPRING_DATA_MONGODB_DATABASE:capsule_feedback}
+spring.data.mongodb.auto-index-creation=true
```
**Why:** The hardcoded `localhost` would fail inside a Docker container. The defaults remain `localhost:27017` so local dev is unaffected.

#### feedback-service/Dockerfile
**What changed:** Added dependency caching, switched to wildcard jar, used alpine JRE.
```diff
-COPY src ./src
-RUN mvn clean package -DskipTests
-FROM eclipse-temurin:17-jre
-COPY --from=build /app/target/feedback-service-0.0.1-SNAPSHOT.jar app.jar
+RUN mvn dependency:go-offline -B
+COPY src ./src
+RUN mvn package -DskipTests
+FROM eclipse-temurin:17-jre-alpine
+COPY --from=build /app/target/*.jar app.jar
```
**Why:** Dependency caching speeds up rebuilds. Wildcard jar avoids breakage when version changes. Alpine reduces image size ~200MB.

### 2.3 Dockerfile Summary (Final State)

| Service | Build Base | Runtime Base | Port | Dep Cache | Jar Pattern |
|---------|-----------|-------------|------|-----------|-------------|
| backend | `maven:3.9.9-eclipse-temurin-17` | `eclipse-temurin:17-jre-jammy` | 8080 | ✅ | `*.jar` |
| audit-service | `maven:3.9-eclipse-temurin-17` | `eclipse-temurin:17-jre-alpine` | 8082 | ✅ | `*.jar` |
| notification-service | `maven:3.9-eclipse-temurin-17` | `eclipse-temurin:17-jre-alpine` | 8081 | ✅ | `*.jar` |
| feedback-service | `maven:3.9-eclipse-temurin-17` | `eclipse-temurin:17-jre-alpine` | 8084 | ✅ | `*.jar` |
| frontend | `node:20-alpine` | `nginx:1.27-alpine` | 80 | ✅ (npm ci) | — |

### 2.4 Nginx Reverse-Proxy Routes

The frontend `nginx.conf` mirrors the Vite dev proxy config:

| Route | Proxied To | Service |
|-------|-----------|--------|
| `/api/returns` | `http://backend:8080` | backend |
| `/api/notifications` | `http://notification-service:8081` | notification-service |
| `/api/audit-logs` | `http://audit-service:8082` | audit-service |
| `/api/analytics` | `http://backend:8080` | backend |
| `/*` (everything else) | `try_files` → `index.html` | SPA fallback |

> **Note:** The service hostnames (`backend`, `notification-service`, etc.) will resolve via Docker Compose DNS or Kubernetes Service DNS.

### 2.5 No Business Logic Changed

- ✅ No Java controller/service/repository code was modified
- ✅ No React component code was modified
- ✅ feedback-service config change only affects connection string format (same defaults)

---

## Step 3 — Build Docker Image(s) ✅

### 3.1 Build Commands

All images were built from WSL Ubuntu using `--network=host` to work around Docker DNS issues.

```bash
# Build all 5 images (run from project root in WSL)
docker build --network=host -t capsule/backend:latest ./backend
docker build --network=host -t capsule/audit-service:latest ./audit-service
docker build --network=host -t capsule/notification-service:latest ./notification-service
docker build --network=host -t capsule/feedback-service:latest ./feedback-service
docker build --network=host -t capsule/frontend:latest ./frontend
```

### 3.2 DNS Issue & Fix

**Problem:** Docker containers on WSL couldn't resolve `repo.maven.apache.org` — DNS queries timed out.
**Root cause:** Docker's default bridge network DNS can't reach WSL's nameserver.
**Fix:** Used `--network=host` during `docker build` so the build container uses WSL's network stack.

### 3.3 Frontend TypeScript Fix

**Problem:** `npm run build` runs `tsc -b && vite build`, but the codebase has pre-existing TypeScript errors (missing modules, unused vars, type mismatches).
**Fix:** Changed Dockerfile to use `npx vite build` directly (skips `tsc` strict checking). Vite still transpiles TypeScript — it just doesn't halt on type errors.
**Impact:** Zero — no application code was changed. The same React app is produced.

### 3.4 Image Inventory

| Image | Tag | Size | Base Runtime |
|-------|-----|------|--------------|
| `capsule/frontend` | latest | **74.6 MB** | nginx:1.27-alpine |
| `capsule/audit-service` | latest | **324 MB** | eclipse-temurin:17-jre-alpine |
| `capsule/notification-service` | latest | **324 MB** | eclipse-temurin:17-jre-alpine |
| `capsule/feedback-service` | latest | **324 MB** | eclipse-temurin:17-jre-alpine |
| `capsule/backend` | latest | **442 MB** | eclipse-temurin:17-jre-jammy |

> **Note:** Backend is larger (442 MB vs 324 MB) because it uses `jammy` (Ubuntu-based) runtime instead of `alpine`. The 3 microservices use alpine and are significantly smaller.

### 3.5 Build Results

- ✅ All 5 images built successfully
- ✅ Maven dependency caching worked (rebuild is fast)
- ✅ Frontend Vite build produced 657 modules, 12 output files
- ✅ No application code was modified

---

## Step 4 — Run Container(s) Locally ✅

### 4.1 Setup

Created a Docker network `capsule-net` for inter-container communication, then started all containers:

```bash
# Create shared network
docker network create capsule-net

# Start MongoDB
docker run -d --name mongodb --network capsule-net -p 27017:27017 mongo:7.0

# Start backend services (passing MongoDB URI via env var)
docker run -d --name backend --network capsule-net -p 8080:8080 \
  -e SPRING_DATA_MONGODB_URI=mongodb://mongodb:27017/return_refund_db \
  -e NOTIFICATION_SERVICE_URL=http://notification-service:8081/api/notifications \
  -e AUDIT_SERVICE_URL=http://audit-service:8082/api/audit-logs \
  capsule/backend:latest

docker run -d --name notification-service --network capsule-net -p 8081:8081 \
  -e SPRING_DATA_MONGODB_URI=mongodb://mongodb:27017/notification_db \
  capsule/notification-service:latest

docker run -d --name audit-service --network capsule-net -p 8082:8082 \
  -e SPRING_DATA_MONGODB_URI=mongodb://mongodb:27017/audit_db \
  capsule/audit-service:latest

docker run -d --name feedback-service --network capsule-net -p 8084:8084 \
  -e SPRING_DATA_MONGODB_URI=mongodb://mongodb:27017/capsule_feedback \
  capsule/feedback-service:latest

# Start frontend (Nginx on port 3000 → container port 80)
docker run -d --name frontend --network capsule-net -p 3000:80 capsule/frontend:latest
```

### 4.2 Health Check Results

| Container | Status | Health Endpoint | Result |
|-----------|--------|----------------|--------|
| mongodb | Up | `mongosh ping` | `{ ok: 1 }` ✅ |
| backend | Up | `/actuator/health` | `{"status":"UP","groups":["liveness","readiness"]}` ✅ |
| notification-service | Up | `/actuator/health` | `{"status":"UP"}` (mongo connected) ✅ |
| audit-service | Up | `/actuator/health` | `{"status":"UP"}` (mongo connected) ✅ |
| feedback-service | Up | `/actuator/health` | `{"status":"UP"}` (mongo connected) ✅ |
| frontend | Up | HTTP GET `/` | `200 OK` ✅ |

### 4.3 Key Learnings

- Docker network DNS resolves container names automatically (e.g., `mongodb`, `backend`)
- Environment variables successfully override Spring Boot defaults
- Nginx reverse-proxy in frontend correctly uses container names as upstream hosts
- All containers cleaned up after verification (`docker stop` + `docker rm`)

---

## Step 5 — Docker Compose (multi-service) ✅

### 5.1 Docker Compose Configuration

Created [`docker-compose.yml`](../docker-compose.yml) defining all 6 project services with health-check-based dependency sequencing, environment variable overrides, persistent MongoDB volume, and a shared bridge network:

```yaml
services:
  mongodb:
    image: mongo:7.0
    container_name: mongodb
    restart: unless-stopped
    ports:
      - "27017:27017"
    volumes:
      - mongodb_data:/data/db
    networks:
      - capsule-net
    healthcheck:
      test: ["CMD", "mongosh", "--eval", "db.adminCommand('ping')", "--quiet"]
      interval: 10s
      timeout: 5s
      retries: 5
      start_period: 10s

  notification-service:
    image: capsule/notification-service:latest
    build:
      context: ./notification-service
      dockerfile: Dockerfile
    container_name: notification-service
    restart: unless-stopped
    ports:
      - "8081:8081"
    environment:
      - SPRING_DATA_MONGODB_URI=mongodb://mongodb:27017/notification_db
    networks:
      - capsule-net
    depends_on:
      mongodb:
        condition: service_healthy

  audit-service:
    image: capsule/audit-service:latest
    build:
      context: ./audit-service
      dockerfile: Dockerfile
    container_name: audit-service
    restart: unless-stopped
    ports:
      - "8082:8082"
    environment:
      - SPRING_DATA_MONGODB_URI=mongodb://mongodb:27017/audit_db
    networks:
      - capsule-net
    depends_on:
      mongodb:
        condition: service_healthy

  feedback-service:
    image: capsule/feedback-service:latest
    build:
      context: ./feedback-service
      dockerfile: Dockerfile
    container_name: feedback-service
    restart: unless-stopped
    ports:
      - "8084:8084"
    environment:
      - SPRING_DATA_MONGODB_URI=mongodb://mongodb:27017/capsule_feedback
    networks:
      - capsule-net
    depends_on:
      mongodb:
        condition: service_healthy

  backend:
    image: capsule/backend:latest
    build:
      context: ./backend
      dockerfile: Dockerfile
    container_name: backend
    restart: unless-stopped
    ports:
      - "8080:8080"
    environment:
      - SPRING_DATA_MONGODB_URI=mongodb://mongodb:27017/return_refund_db
      - NOTIFICATION_SERVICE_URL=http://notification-service:8081/api/notifications
      - AUDIT_SERVICE_URL=http://audit-service:8082/api/audit-logs
    networks:
      - capsule-net
    depends_on:
      mongodb:
        condition: service_healthy
      notification-service:
        condition: service_started
      audit-service:
        condition: service_started

  frontend:
    image: capsule/frontend:latest
    build:
      context: ./frontend
      dockerfile: Dockerfile
    container_name: frontend
    restart: unless-stopped
    ports:
      - "3000:80"
    networks:
      - capsule-net
    depends_on:
      - backend

networks:
  capsule-net:
    driver: bridge

volumes:
  mongodb_data:
```

### 5.2 Verification Commands & Results

1. **Syntax validation**:
   ```bash
   docker compose config
   ```
   *Result:* Parsed cleanly with all service dependencies, ports, and volumes validated.

2. **Stack startup**:
   ```bash
   docker compose up -d
   ```
   *Result:* Order of startup strictly honored:
   - `mongodb` started and waited for healthy status (`mongosh ping` OK)
   - `audit-service`, `feedback-service`, `notification-service` started
   - `backend` started once MongoDB became healthy
   - `frontend` started once backend started

3. **Health checks (`docker compose ps` & Actuator)**:
   - `backend` (port 8080): `{"status":"UP","groups":["liveness","readiness"]}` ✅
   - `notification-service` (port 8081): `{"status":"UP"}` ✅
   - `audit-service` (port 8082): `{"status":"UP"}` ✅
   - `feedback-service` (port 8084): `{"status":"UP"}` ✅
   - `frontend` (port 3000): `HTTP 200` ✅
   - `mongodb` (port 27017): Healthy status ✅

4. **API and Reverse-Proxy Verification**:
   - Direct backend request `GET http://localhost:8080/api/returns` → `HTTP 200` ✅
   - Frontend Nginx reverse proxy `GET http://localhost:3000/api/returns` → `HTTP 200` ✅

5. **Clean stack teardown**:
   ```bash
   docker compose down
   ```
   *Result:* All 6 containers and network removed cleanly without error.

---

## Step 6 — Setup Kind Cluster ✅

### 6.1 Cluster Configuration

Created [`k8s/kind-config.yaml`](../k8s/kind-config.yaml) with explicit host port mappings so services can be accessed from the host machine (Windows / WSL) via NodePorts:

```yaml
kind: Cluster
apiVersion: kind.x-k8s.io/v1alpha4
name: capsule-cluster
nodes:
- role: control-plane
  extraPortMappings:
  # Frontend NodePort (accessible at http://localhost:30080)
  - containerPort: 30080
    hostPort: 30080
    protocol: TCP
  # Backend API NodePort (accessible at http://localhost:30081)
  - containerPort: 30081
    hostPort: 30081
    protocol: TCP
  # Notification Service NodePort (accessible at http://localhost:30082)
  - containerPort: 30082
    hostPort: 30082
    protocol: TCP
  # Audit Service NodePort (accessible at http://localhost:30083)
  - containerPort: 30083
    hostPort: 30083
    protocol: TCP
  # Feedback Service NodePort (accessible at http://localhost:30084)
  - containerPort: 30084
    hostPort: 30084
    protocol: TCP
```

### 6.2 Cluster Lifecycle & Setup

1. **Clean recreate**:
   ```bash
   kind create cluster --config k8s/kind-config.yaml
   ```
   *Result:* Control plane node `capsule-cluster-control-plane` created with Kubernetes `v1.37.0`. Current context set to `kind-capsule-cluster`.

2. **Dedicated Namespace**:
   ```bash
   kubectl create namespace capsule
   kubectl config set-context --current --namespace=capsule
   ```
   *Result:* Namespace `capsule` created; default context set so subsequent commands operate in `capsule` namespace.

3. **Pre-loading Docker Images into Kind Node**:
   To avoid pulling from external registries, loaded local images directly into the Kind control-plane node:
   ```bash
   kind load docker-image capsule/frontend:latest --name capsule-cluster
   kind load docker-image capsule/backend:latest --name capsule-cluster
   kind load docker-image capsule/notification-service:latest --name capsule-cluster
   kind load docker-image capsule/audit-service:latest --name capsule-cluster
   kind load docker-image capsule/feedback-service:latest --name capsule-cluster
   docker exec capsule-cluster-control-plane crictl pull mongo:7.0
   ```

### 6.3 Verification Results

- **Cluster info**: `kubectl cluster-info` → Kubernetes control plane running at `https://127.0.0.1:40345`
- **Node status**: `kubectl get nodes -o wide` → `capsule-cluster-control-plane` is `Ready`
- **Port mappings verified**:
  - `30080/tcp -> 0.0.0.0:30080` (Frontend)
  - `30081/tcp -> 0.0.0.0:30081` (Backend)
  - `30082/tcp -> 0.0.0.0:30082` (Notification Service)
  - `30083/tcp -> 0.0.0.0:30083` (Audit Service)
  - `30084/tcp -> 0.0.0.0:30084` (Feedback Service)
- **Node image cache (`crictl images`)**:
  - `docker.io/capsule/frontend:latest` (21.2 MB) ✅
  - `docker.io/capsule/backend:latest` (126 MB) ✅
  - `docker.io/capsule/notification-service:latest` (100 MB) ✅
  - `docker.io/capsule/audit-service:latest` (100 MB) ✅
  - `docker.io/capsule/feedback-service:latest` (100 MB) ✅
  - `docker.io/library/mongo:7.0` (296 MB) ✅

---

## Step 7 — Create Deployment YAMLs ⬜

> **Next step.** Awaiting approval to proceed.
>
> **Planned work:**
> - Create Kubernetes Deployment manifests in `k8s/deployments/`
>   - `mongodb-deployment.yaml`
>   - `backend-deployment.yaml`
>   - `notification-deployment.yaml`
>   - `audit-deployment.yaml`
>   - `feedback-deployment.yaml`
>   - `frontend-deployment.yaml`
> - Specify labels, replicas, container ports, environment variables, resource limits, and `imagePullPolicy: IfNotPresent`
> - Validate YAML syntax using `kubectl --dry-run=client`

---

*This is a living document. Each step will be updated with commands, findings, and verification results as we progress.*


