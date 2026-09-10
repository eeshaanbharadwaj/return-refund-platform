# Learning Guide — Docker, Kubernetes, Jenkins, and Nexus

**Project:** CAP-19 Return & Refund Platform  
**Audience:** Beginners who want to understand the DevOps pieces **as they exist in this repository**  
**Rule used while writing:** every project claim is taken from files in this repo or from `docs/devops/Jenkins_Operations_Runbook.md` / `docs/Jenkins_Implementation_Plan.md`. Where something is **not** in the repo (for example a `Jenkinsfile` Kubernetes deploy stage), this guide says so.

Related reading:

- Root [README.md](../README.md)
- [Jenkins Operations Runbook](devops/Jenkins_Operations_Runbook.md)
- [Jenkins Implementation Plan](Jenkins_Implementation_Plan.md)
- [Docker and Kubernetes roadmap](devops/docker-k8s-roadmap.md)

---

## How to use this document

Read it in order:

1. Simple meaning of each tool  
2. Why the tool exists (the problem it solves)  
3. Everyday analogy  
4. **Exactly how this project uses it** (folders, files, ports)  
5. How the four tools work together here  
6. Practice questions you can use in a demo or interview  

If a reviewer asks “is X implemented?”, answer from the **Evidence** boxes, not from general internet knowledge.

---

## 0. Picture of this project (application first)

Before Docker or Jenkins, remember **what the application does**.

This is an e-commerce **return and refund** workspace with four demo roles (customer, warehouse inspector, refund analyst, inventory operations). There is **no real login** — the UI is a role picker (`frontend/src/pages/LoginPage.tsx`).

Runnable pieces in the repo:

| Piece | Folder | Runtime port (local / Compose) | Role |
|---|---|---|---|
| React UI | `frontend/` | 5173 (Vite) or host `3000` → container `80` in Compose | Role dashboards |
| Core API | `backend/` | 8080 | Returns, inspection, refund decision, local analytics |
| Notifications | `notification-service/` | 8081 | Simulated notifications stored in MongoDB |
| Audit | `audit-service/` | 8082 | Central audit logs |
| Feedback | `feedback-service/` | 8084 | Post-refund ratings |
| Database | MongoDB 7 | 27017 | Four databases, one engine |

There is **no** `express-api/` folder. There is **no** standalone analytics microservice on port 8083. Operations charts use `GET /api/returns/operations/analytics` on the core backend (with an unused client that would call port 8083 if such a service existed).

```mermaid
flowchart TB
  subgraph users [People using the UI]
    C[Customer]
    I[Inspector]
    A[Analyst]
    O[Operations]
  end

  FE[frontend React SPA]

  C --> FE
  I --> FE
  A --> FE
  O --> FE

  FE -->|/api/returns| BE[backend :8080]
  FE -->|/api/notifications| NS[notification-service :8081]
  FE -->|/api/audit-logs| AS[audit-service :8082]
  FE -->|/api/feedback| FS[feedback-service :8084]

  BE --> NS
  BE --> AS
  FS -->|RETURN_SERVICE_URL| BE

  BE --> M[(MongoDB :27017)]
  NS --> M
  AS --> M
  FS --> M
```

You now have an **application**. Docker, Kubernetes, Jenkins, and Nexus are **how this application is packaged, stored, tested, and run** — they are not extra business features.

---

## 1. Docker

### 1.1 What is Docker? (beginner)

Docker lets you put an application **and everything it needs to run** into a **container**.

A container is a small, isolated process with its own files, not a full extra Windows/Linux install like a traditional virtual machine.

**Image** = recipe / snapshot (read-only).  
**Container** = a running copy of that image.

You write a `Dockerfile` that says: start from a base image, copy source, build, expose a port, start the process.

### 1.2 Why Docker exists

Without Docker, each developer (and each server) must install the **same** Java, Maven, Node, Nginx, and MongoDB versions, in the same order, with the same environment variables. Small differences cause “it works on my machine.”

Docker solves:

- **Same runtime everywhere** — the image carries the JRE or Nginx you chose  
- **Isolation** — backend on 8080 does not fight with another Java app on the same laptop **as long as ports are mapped carefully**  
- **Repeatable start** — `docker compose up` starts the whole stack instead of five terminals of `mvn spring-boot:run`

### 1.3 Analogy

Think of a **lunchbox**. The food (your JAR or React build) plus utensils (JRE / Nginx) travel together. The kitchen (your laptop or a server) only needs to know how to open lunchboxes (Docker Engine). It does not need to re-cook the meal from a handwritten recipe every time.

### 1.4 How Docker is implemented in **this** project

**Evidence — Dockerfiles (multi-stage builds):**

| File | Stage 1 (build) | Stage 2 (run) | Exposed port |
|---|---|---|---|
| `backend/Dockerfile` | `maven:3.9.9-eclipse-temurin-17`, `mvn package -DskipTests` | `eclipse-temurin:17-jre-jammy`, `java -jar /app/app.jar` | 8080 |
| `audit-service/Dockerfile` | Maven Temurin 17 | `eclipse-temurin:17-jre-alpine` | 8082 |
| `notification-service/Dockerfile` | Maven Temurin 17 | `eclipse-temurin:17-jre-alpine` | 8081 |
| `feedback-service/Dockerfile` | Maven Temurin 17 | `eclipse-temurin:17-jre-alpine` | 8084 |
| `frontend/Dockerfile` | `node:20-alpine`, `vite build` | `nginx:1.27-alpine` + `frontend/nginx.conf` | 80 |

Java images **skip tests inside Docker** (`-DskipTests`). Tests are expected to run **before** image build (GitHub Actions and Jenkins). That keeps images smaller and avoids running the test suite twice inside Maven’s Docker layer.

The frontend container does **not** run Vite in production. Nginx serves static files and **reverse-proxies** API paths to Compose/Kubernetes service names (`backend`, `notification-service`, `audit-service`, `feedback-service`). See `frontend/nginx.conf`.

**Evidence — Compose:** `docker-compose.yml`

Services defined: `mongodb` (`mongo:7.0`), `notification-service`, `audit-service`, `feedback-service`, `backend`, `frontend`.

They share network `capsule-net`. MongoDB has a healthcheck. Backend `depends_on` MongoDB (healthy) plus notification and audit (started). Images are named `capsule/<service>:latest` **in Compose**.

Host ports:

| Compose service | Host mapping |
|---|---|
| mongodb | 27017 |
| notification-service | 8081 |
| audit-service | 8082 |
| feedback-service | 8084 |
| backend | 8080 |
| frontend | **3000 → 80** |

**Important difference vs Kubernetes:** Compose uses **local image names** `capsule/...:latest`. Kubernetes Deployments (after the Nexus work) pull **`172.20.0.3:8092/capsule/<service>:<12-char-commit-sha>`**. Those are two packaging paths. Do not mix them up in a demo.

```mermaid
flowchart LR
  subgraph compose [docker-compose.yml]
    FE[frontend :3000]
    BE[backend :8080]
    N[notification :8081]
    A[audit :8082]
    F[feedback :8084]
    DB[(mongodb :27017)]
  end
  FE --> BE
  FE --> N
  FE --> A
  FE --> F
  BE --> N
  BE --> A
  F --> BE
  BE --> DB
  N --> DB
  A --> DB
  F --> DB
```

### 1.5 Interview / demo Q&A — Docker

**Q: What is the difference between an image and a container?**  
**A:** An image is the packaged filesystem and start command. A container is a running instance. This project builds five application images from five Dockerfiles.

**Q: Why two stages in the Dockerfiles?**  
**A:** Stage 1 needs Maven or Node to compile. Stage 2 only needs a JRE or Nginx. The final image does not need the full compiler toolchain.

**Q: Does `docker compose up` use Nexus?**  
**A:** No. Compose builds from local Dockerfiles and tags `capsule/*:latest`. Nexus is used by the Jenkins push stage and by Kind pulls.

**Q: Why is the UI on port 3000 in Docker but 5173 on a laptop?**  
**A:** 5173 is the Vite **dev** server (`npm run dev`). Compose and Kubernetes run the **Nginx** image on port 80; Compose publishes it as 3000 on the host.

### 1.6 How to explain Docker to an SME / reviewer

> “We stopped asking reviewers to install JDK, Maven, Node, and five Spring Boot processes. Each service has a Dockerfile. `docker-compose.yml` starts MongoDB and all five apps on one Docker network so service names like `backend` resolve. The frontend image is Nginx, not Vite, so production routing matches Kubernetes.”

---

## 2. Kubernetes

### 2.1 What is Kubernetes? (beginner)

Kubernetes (often “K8s”) is a **cluster operating system for containers**. You describe the **desired state** (how many copies, which image, which port, health checks). Kubernetes **creates, restarts, and replaces** containers to match that description.

You do not SSH into a server and start `java -jar` by hand for every replica.

Core words:

| Word | Simple meaning | In this project |
|---|---|---|
| Cluster | A group of machines Kubernetes controls | Kind cluster named `capsule-cluster` (`k8s/kind-config.yaml`) |
| Node | One machine in the cluster | One Kind **control-plane** node |
| Pod | Smallest running unit (usually 1 container here) | One pod per replica of backend, frontend, etc. |
| Deployment | “Keep N copies of this app running” | `k8s/deployments/*.yaml` |
| Service | Stable network name and port in front of pods | `k8s/services/*.yaml` |
| Namespace | A named bucket of objects | `capsule` (used in manifests; there is **no** namespace YAML in `k8s/`) |
| ConfigMap | Non-secret settings | `k8s/configmaps/capsule-configmap.yaml` |
| Secret | Sensitive-ish strings | `k8s/secrets/capsule-secret.yaml` (MongoDB URIs as `stringData`) |
| HPA | Automatic replica count from CPU | `k8s/hpa/backend-hpa.yaml` |
| Probe | Health check | Actuator `/actuator/health/liveness` and `/readiness` on Java services |

### 2.2 Why Kubernetes exists

Docker Compose is excellent for **one machine, one `up` command**. It does not, by itself:

- Restart a crashed replica across a cluster  
- Expose a **Service DNS name** inside a cluster (`http://backend:8080`)  
- Scale copies from 2 to 5 based on CPU  
- Roll out a new image while keeping some old pods running  

Kubernetes solves **orchestration**: desired state, health, scaling, and rolling updates.

### 2.3 Analogy

Compose is **one kitchen with labeled pots on one stove**.  
Kubernetes is a **restaurant kitchen manager**: “I want two ovens always baking backend; if one burns, start another; if orders spike, add ovens up to five; guests enter through door 30080.”

This internship cluster is **Kind** (Kubernetes **in** Docker) — a real Kubernetes API, on your laptop, not a cloud vendor account.

### 2.4 How Kubernetes is implemented in **this** project

**Cluster:** `k8s/kind-config.yaml`  
Name: `capsule-cluster`. Extra port mappings from the Kind node to the host:

| Host / NodePort | Typical use |
|---|---|
| 30080 | Frontend |
| 30081 | Backend |
| 30082 | Notification |
| 30083 | Audit |
| 30084 | Feedback |

**Namespace:** all application manifests use `namespace: capsule`. Creating that namespace is a **cluster prerequisite** (documented in the Jenkins plan as not having a YAML in `k8s/`).

**Deployments** (`k8s/deployments/`):

| File | Replicas (as committed) | Image (as committed) | Pull policy | Pull secret |
|---|---|---|---|---|
| `backend-deployment.yaml` | 2 | `172.20.0.3:8092/capsule/backend:471d33a150df` | Always | `nexus-registry-credentials` |
| `frontend-deployment.yaml` | 2 (RollingUpdate: maxSurge 1, maxUnavailable 0) | `.../frontend:471d33a150df` | Always | same |
| `audit-deployment.yaml` | 1 | `.../audit-service:471d33a150df` | Always | same |
| `notification-deployment.yaml` | 1 | `.../notification-service:471d33a150df` | Always | same |
| `feedback-deployment.yaml` | 1 | `.../feedback-service:471d33a150df` | Always | same |
| `mongodb-deployment.yaml` | 1 | `mongo:7.0` (Docker Hub, **not** Nexus) | IfNotPresent | none |

The tag `471d33a150df` is the **12-character Git SHA** recorded in the runbook as the last successfully deployed Jenkins build (#5). Kubernetes always pulls from Nexus for the five app images.

**ConfigMap `capsule-config`:** in-cluster URLs such as `http://notification-service:8081/api/notifications`, `http://backend:8080` (used as `RETURN_SERVICE_URL` on feedback).

**Secret `capsule-secret`:** MongoDB URIs per service (`mongodb://mongodb:27017/...`). These are **not** Jenkins passwords. The **registry** secret `nexus-registry-credentials` is **not** in Git; it is created with `kubectl` (runbook §7).

**Services:** NodePort for apps; MongoDB is **ClusterIP only** (not published on the host in the Service YAML).

**HPA:** `k8s/hpa/backend-hpa.yaml` — scales Deployment `backend` between **2 and 5** replicas targeting **50% CPU**. Needs metrics-server (`k8s/metrics-server/metrics-server.yaml`).

**Probes:** backend uses 30s/20s initial delays. Audit, notification, and feedback use **90s liveness / 60s readiness** and `failureThreshold: 5` because the runbook documents JVM startup under CPU contention when Jenkins, Nexus, and Kind run together.

**Rollback:** frontend Deployment has annotation `kubernetes.io/change-cause: "Rollback to v1.0.0"`. The runbook documents `kubectl rollout undo`. The Jenkins plan marks a **tested rollback drill as pending**.

**Jenkins does not apply Kubernetes in the `Jenkinsfile`.** After a green build, promotion is a **manual** `kubectl diff` / `kubectl apply` of `k8s/deployments/` (runbook §7).

```mermaid
flowchart TB
  subgraph host [Developer laptop]
    Browser
  end

  subgraph kind [Kind cluster capsule-cluster]
    subgraph ns [namespace capsule]
      FE[frontend Deployment 2 replicas]
      BE[backend Deployment 2 replicas HPA 2-5]
      N[notification 1]
      A[audit 1]
      F[feedback 1]
      DB[mongodb 1]
      CM[ConfigMap capsule-config]
      SE[Secret capsule-secret]
    end
  end

  Nexus[Nexus Docker registry :8092]

  Browser -->|NodePort 30080| FE
  Browser -->|30081-30084| BE
  Nexus -->|imagePullSecrets| FE
  Nexus --> BE
  Nexus --> N
  Nexus --> A
  Nexus --> F
  CM --> BE
  CM --> F
  SE --> BE
  SE --> N
  SE --> A
  SE --> F
  BE --> DB
```

### 2.5 Interview / demo Q&A — Kubernetes

**Q: Why Kind instead of minikube or a cloud cluster?**  
**A:** The documented target in the Jenkins plan and runbook is a **local Kind cluster** named `capsule-cluster`, matching `k8s/kind-config.yaml`. It is Kubernetes for internship evaluation, not a production EKS/AKS claim.

**Q: Why `imagePullPolicy: Always`?**  
**A:** App images are identified by **commit SHA** on Nexus. Always pulling avoids serving a stale local layer when the tag is reused on a different digest (SHA tags should be unique per commit).

**Q: Why is MongoDB not on Nexus?**  
**A:** The Jenkins plan states MongoDB stays the upstream `mongo:7.0` image and is **not rebuilt** by Jenkins.

**Q: Does HPA apply to all services?**  
**A:** No. Only `backend-hpa` exists in `k8s/hpa/`.

### 2.6 How to explain Kubernetes to an SME / reviewer

> “Compose proves the five containers work together. Kind is a real Kubernetes API on the laptop. Deployments declare replica counts, Actuator probes, CPU/memory, and ConfigMap/Secret injection. Backend can scale 2–5 via HPA. Images come from Nexus using a pull secret that is not committed. Jenkins builds and pushes; a human applies manifests after review.”

---

## 3. Jenkins

### 3.1 What is Jenkins? (beginner)

Jenkins is an automation server. You describe a **pipeline** (a list of stages). Jenkins checks out Git, runs commands, stores logs, and can archive test reports.

This project stores the pipeline in a root **`Jenkinsfile`** (Pipeline as Code). The job name in the runbook is **`ci-cd-pipeline`**. It is a **simple Pipeline job** (not Multibranch). It loads the script from SCM.

### 3.2 Why Jenkins exists

Without a pipeline, a human must remember: run four Maven modules, start Mongo for integration tests, run npm test/lint/build, then `docker build` five times, then log in to a registry. People skip steps under time pressure.

Jenkins solves:

- **One recorded procedure** for every build  
- **Fail-fast quality** — unit tests, integration tests, frontend gates  
- **Traceability** — commit SHA + build number on images  
- **Secrets in Jenkins**, not in the `Jenkinsfile` (`withCredentials` for `nexus-credentials`)

### 3.3 Analogy

Jenkins is a **checklist robot**. You press **Build Now**. It cannot “forget” frontend lint. If Maven fails, it should not push images (later stages do not run).

### 3.4 How Jenkins is implemented in **this** project

**Evidence — `Jenkinsfile` (what the file actually runs):**

| Stage | What it does |
|---|---|
| Checkout & Metadata | Resolves Git SHA; sets `GIT_SHORT_SHA` to first **12** characters |
| Toolchain Check | Prints `java`, `mvn`, `node`, `npm`, `docker` versions |
| Backend Unit Tests | `backend`, `audit-service`, `notification-service`, `feedback-service`. Backend uses `-Dtest='!*IntegrationTest'` |
| Backend Integration Tests | Starts throwaway `mongo:7.0` named `mongo-ci-$BUILD_NUMBER` on host port **27117**, runs `*IntegrationTest`, then removes the container |
| Frontend Validation | `npm ci`, `npm run test`, `npm run lint`, `npm run build` in `frontend/` |
| Build Docker Images | **Only if** `GIT_BRANCH` ends with `main`. Builds five images tagged `capsule/<svc>:<sha>` and `capsule/<svc>:build-<BUILD_NUMBER>` |
| Push Images to Nexus | Same `main` gate. `docker login` to `localhost:8092` using credential ID `nexus-credentials`, retag + push, `docker logout` |

**Options in the file:** `disableConcurrentBuilds()`, timestamps, **45 minute** timeout, keep **20** builds, default checkout enabled.

**Not in the `Jenkinsfile`:**

- No `kubectl apply` / Kind deploy stage  
- No webhook (runbook: **manual Build Now only**)  
- No Sonar / dependency-audit stage (plan step 6 **Deferred**)  
- No promotion-approval stage (plan step 12 **Pending**)

The **comment at the top of `Jenkinsfile`** still says the pipeline does not push images. The **stages below that comment do push to Nexus**. When you demo, describe the **stages**, not the stale header comment.

**Split with GitHub Actions** (runbook §1 and `.github/workflows/ci.yml`):

| System | Trigger | What it does |
|---|---|---|
| GitHub Actions | Push / PR to `main` | Same Java unit + backend integration (service container Mongo) + frontend test/lint/build. **No images, no deploy** |
| Jenkins | Manual | Same validation **plus** Docker build and Nexus push on `main` |

Do not tell a reviewer that Jenkins replaced GitHub Actions. Both are in the repo on purpose.

**Environment notes from the runbook (laptop/WSL), not from application Java code:**

- Jenkins UI documented at `http://localhost:8080` on WSL — **this can collide with the backend’s port 8080** if both bind the same host; that is an environment layout, not an application feature  
- Agent Java **21** vs POM `java.version` **17** (backward compatible)  
- Agent Node **22** because Node 20 broke `jsdom`/`vitest` on that agent; GitHub Actions still uses Node **20**  
- Jenkins security documented as **disabled** for local internship use — not acceptable for a shared server  

```mermaid
flowchart TD
  Dev[Developer clicks Build Now]
  J[Jenkins job ci-cd-pipeline]
  T[Unit tests 4 modules]
  I[Integration tests + temp Mongo 27117]
  F[Frontend test lint build]
  D[docker build 5 images]
  N[docker push localhost:8092]
  K[Manual kubectl apply Kind]

  Dev --> J
  J --> T --> I --> F
  F -->|branch ends with main| D --> N
  N -.->|not automated in Jenkinsfile| K
```

### 3.5 Interview / demo Q&A — Jenkins

**Q: Why is image build gated on `main`?**  
**A:** The `when` expression requires `GIT_BRANCH` to end with `main`. Feature branches can still run tests if you point the job at them, but this file will **skip** build/push unless that branch condition is true.

**Q: Why a throwaway Mongo on 27117?**  
**A:** So integration tests do not use the developer’s port 27017 database. The container is removed in `post { always }`.

**Q: Are passwords in Git?**  
**A:** Nexus login uses Jenkins credential ID `nexus-credentials`. The `Jenkinsfile` references the ID, not the password.

### 3.6 How to explain Jenkins to an SME / reviewer

> “GitHub Actions is the merge gate so PRs cannot skip tests. Jenkins on the WSL agent is the delivery pipeline: it repeats those tests, then on main it builds five images tagged with the Git SHA and the Jenkins build number, and it pushes them to Nexus. We did not put kubectl in the pipeline yet, so cluster apply stays a reviewed manual step. That is an honest internship boundary, not a hidden gap.”

---

## 4. Nexus

### 4.1 What is Nexus? (beginner)

**Sonatype Nexus Repository** is a server that **stores build outputs** (artifacts). Companies often store Maven JARs **and** Docker images there.

In **this** project, the implemented use that appears in `Jenkinsfile` and Kubernetes manifests is a **Docker hosted repository**, not a Maven proxy stage in the pipeline.

### 4.2 Why Nexus exists

Without a registry, Kubernetes can only run images that already exist **on that node** (`imagePullPolicy: IfNotPresent` + local `kind load`). That does not prove “we published a version.”

A registry solves:

- **One place** to look up `capsule/backend:<sha>`  
- **Auth** for pull (`imagePullSecrets`)  
- **Separation** of “built on Jenkins” vs “running in Kind”  

### 4.3 Analogy

Nexus is the **warehouse**. Jenkins is the **factory**. Kubernetes is the **store** that restocks from the warehouse, not from the factory floor.

### 4.4 How Nexus is implemented in **this** project

**Evidence in source / ops docs:**

| Item | Where it is recorded |
|---|---|
| Registry host used by Jenkins | `Jenkinsfile` `NEXUS_REGISTRY = 'localhost:8092'` |
| Credential ID | `NEXUS_CREDENTIALS_ID = 'nexus-credentials'` |
| Image names pushed | `localhost:8092/capsule/<service>:<12-char-sha>` and `:build-<BUILD_NUMBER>` |
| UI / hosted repo name | Runbook: UI `http://localhost:8091`, hosted Docker repo **`capsule-docker`**, HTTP (insecure) registry |
| What Kind pulls | Deployments use **`172.20.0.3:8092/capsule/...`** — Nexus’s IP **on the `kind` Docker network**, not `localhost` (localhost inside a Pod would mean the Pod itself) |
| Making Kind trust HTTP registry | Runbook: `docker network connect kind nexus`, containerd `hosts.toml` for `http://<nexus-ip>:8092`, restart containerd |
| Pull secret | Kubernetes Secret `nexus-registry-credentials` created with kubectl, **not committed** |

Nexus itself is **not** defined in `docker-compose.yml` and **not** a Kubernetes Deployment in `k8s/`. It is a **self-hosted process** next to Kind/Jenkins, documented in the runbook.

```mermaid
sequenceDiagram
  participant J as Jenkins
  participant D as Docker engine
  participant Nx as Nexus :8092
  participant K as Kind kubelet

  J->>D: docker build capsule/backend:SHA
  J->>Nx: docker login localhost:8092
  J->>Nx: docker push .../capsule/backend:SHA
  Note over K: Human applies Deployment YAML
  K->>Nx: pull 172.20.0.3:8092/capsule/backend:SHA
  K->>K: start Pod
```

### 4.5 Interview / demo Q&A — Nexus

**Q: Why `localhost:8092` in Jenkins but `172.20.0.3` in YAML?**  
**A:** Jenkins runs on the WSL/host network, so `localhost:8092` reaches Nexus. Kind nodes run in Docker; they reach Nexus via the **kind network IP**. If that IP changes after recreate, manifests and containerd config must be updated (runbook §7).

**Q: Is Nexus storing our Maven JARs?**  
**A:** The implemented pipeline only **logs in and pushes Docker images**. There is no `mvn deploy` to Nexus in `Jenkinsfile`.

**Q: Why HTTP, not HTTPS?**  
**A:** The runbook states the registry is **plain HTTP**, registered as insecure on the Docker daemon and as an HTTP host in Kind’s containerd. That is a local lab choice, not a production TLS design.

### 4.6 How to explain Nexus to an SME / reviewer

> “Nexus is our Docker warehouse. Jenkins publishes five images with immutable commit tags. Kind is configured to pull those images over HTTP using a registry IP on the kind network and a docker-registry pull secret. Compose still builds locally and does not need Nexus. We are not claiming Nexus as a Maven proxy in this internship slice.”

---

## 5. How they work together in this project

### 5.1 Two legitimate run paths (do not confuse them)

```mermaid
flowchart TB
  subgraph pathA [Path A: local Compose]
    DC[docker compose up --build]
    IMG1[capsule/*:latest on this machine]
    UP[Apps on 3000 and 8080-8084]
    DC --> IMG1 --> UP
  end

  subgraph pathB [Path B: Jenkins plus Kind]
    JB[Jenkinsfile tests then build then push]
    NX[Nexus capsule-docker]
    YML[k8s/deployments SHA 471d33a150df]
    KD[Kind namespace capsule]
    JB --> NX
    YML --> KD
    NX --> KD
  end
```

**Path A** is in `docker-compose.yml` + Dockerfiles.  
**Path B** is `Jenkinsfile` + Nexus + `k8s/` + manual apply.

### 5.2 End-to-end workflow (Path B, as documented)

1. Developer commits to Git (`github-credentials` used by Jenkins to checkout).  
2. GitHub Actions may already have run tests on a PR.  
3. Operator opens Jenkins job `ci-cd-pipeline` and clicks **Build Now**.  
4. Jenkins runs toolchain, four-module unit tests, Mongo integration tests, frontend quality.  
5. On `main`, Jenkins builds five Docker images and pushes SHA + build tags to Nexus `:8092`.  
6. Operator confirms images in Nexus (runbook uses the Nexus search API).  
7. Operator updates Deployment `image:` fields if the SHA changed, `kubectl diff`, then `kubectl apply -f k8s/deployments/`.  
8. Kind pulls via `nexus-registry-credentials`.  
9. Smoke: host ports 30080–30084 as in runbook §8.  
10. Optional: `kubectl rollout undo` if a rollout is bad (drill still pending in the plan).

### 5.3 Benefits this project actually gained

These are benefits **supported by files**, not marketing:

| Benefit | Evidence |
|---|---|
| Repeatable multi-service runtime | `docker-compose.yml` + five Dockerfiles + frontend Nginx |
| Cluster-style deployment on a laptop | `k8s/` Deployments, Services, probes, ConfigMap, Secret, Kind port maps |
| Backend elasticity | `backend-hpa.yaml` min 2 max 5 at 50% CPU + metrics-server |
| Automated test + image publish | `Jenkinsfile` stages + archived Surefire / `frontend/dist` |
| Image identity | Tags `GIT_SHORT_SHA` and `build-BUILD_NUMBER`; K8s pin to SHA `471d33a150df` |
| Merge vs deliver split | `.github/workflows/ci.yml` vs Jenkins manual delivery |
| Registry-backed pulls | Nexus + `imagePullSecrets` + `imagePullPolicy: Always` |

Honest **non-benefits / limits** (say these if asked; they raise evaluation marks):

- Kubernetes apply is **not** in Jenkins  
- Rollback **not** proven as a drill  
- Jenkins **unsecured** locally  
- Nexus HTTP  
- App **auth** is still a demo role picker  
- Payments and email/SMS are simulated  
- Compose still uses `:latest`  
- `capsule-secret.yaml` stores Mongo URIs in Git as `stringData`  
- Feedback `application.properties` still contains a localhost default; cluster injects `RETURN_SERVICE_URL` via ConfigMap  

---

## 6. Mini glossary

| Term | Meaning here |
|---|---|
| SHA tag | First 12 characters of Git commit used as Docker tag |
| NodePort | Opens a port on the Kind node; Kind config maps it to localhost |
| Actuator | Spring Boot health URLs used as K8s probes |
| Surefire | Maven test XML reports Jenkins archives |
| Kind | Kubernetes running inside Docker containers |

---

## 7. Suggested demo talking order (learning)

1. Show four roles in the UI (Compose **or** Kind — say which).  
2. Show `docker-compose.yml` service list.  
3. Show one Dockerfile two-stage idea.  
4. Show `Jenkinsfile` stage names and the `main` gate.  
5. Show Nexus as “where SHA images live.”  
6. Show one Deployment `image:` line and `imagePullSecrets`.  
7. Show HPA YAML.  
8. State what is **manual** (kubectl apply) so you sound accurate.

That sequence matches the real system, not a textbook CI/CD cartoon.
