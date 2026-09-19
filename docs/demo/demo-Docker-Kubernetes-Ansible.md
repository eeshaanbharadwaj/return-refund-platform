# CAP-19 Return & Refund Platform

**Capstone Demo** — how the after-sales system is packaged, tested, stored, and run.

---

## 1. What the platform is

One workspace for the return lifecycle.

```mermaid
flowchart LR
  C[Customer] --> I[Inspector] --> A[Analyst] --> O[Operations]wa3qa21zq
```

- **Customer** — raise a return and track status  
- **Inspector** — record condition and disposition  
- **Analyst** — approve or reject; simulated payment callback  
- **Operations** — KPIs, alerts, audit, feedback  

The UI is a **role picker**. There is no SSO, JWT, or Spring Security. Payments, carriers, and real email/SMS are **simulated**.

---

## 2. What runs

Five applications plus MongoDB. Not a monolith. No Express folder. No analytics microservice.

| Component | Role | Port |
|---|---|---|
| Frontend (React → Nginx in containers) | Role dashboards | 5173 dev / 80 container |
| Backend | Returns, inspection, decision, analytics | 8080 |
| Notification | Simulated notifications | 8081 |
| Audit | Central audit log | 8082 |
| Feedback | Post-refund ratings | 8084 |
| MongoDB 7 | Four databases on one engine | 27017 |

```mermaid
flowchart LR
  B[Browser] --> N[Nginx]
  N --> BE[Backend]
  N --> NT[Notify]
  N --> AU[Audit]
  N --> FB[Feedback]
  BE --> NT
  BE --> AU
  FB --> BE
  BE --> M[(MongoDB)]
  NT --> M
  AU --> M
  FB --> M
```

- Nginx fronts `/api/...`  
- Backend calls notify and audit  
- Feedback calls backend before accepting a rating  

Kind NodePorts: UI `30080` · backend `30081` · notify `30082` · audit `30083` · feedback `30084`.

---

## 3. Why these tools

**Problem before this work**

- Host JDK, Maven, Node, Mongo, and five processes by hand  
- Failures look like bugs; they are often environment drift  
- GitHub Actions already tested PRs — it did **not** publish images  
- Kind could only run whatever sat in the local Docker cache  
- No durable identity for “what is in the cluster”

**What each tool does here**

```mermaid
flowchart LR
  D[Docker / Compose] --> K[Kind]
  J[Jenkins] --> X[Nexus]
  X --> K
```

| Tool | In this project |
|---|---|
| Docker | Multi-stage images: Maven/Node build → JRE or Nginx runtime |
| Compose | One-command local stack on `capsule-net` |
| Kind | Desired state: replicas, probes, ConfigMap, Secret, backend HPA |
| GitHub Actions | Merge **test gate** only |
| Jenkins | Same tests, then image build and Nexus push on `main` (Build Now) |
| Nexus | Docker hosted repo `capsule-docker` — **images only**, not Maven |

**Key point:** each tool owns one part of the delivery chain. Docker packages, Jenkins verifies and publishes, Nexus stores, Ansible applies repeatable cluster actions, and Kubernetes runs the declared image versions.

---
---

## 4. Docker and Compose

```mermaid
flowchart LR
    CI["CI Pipeline<br/>Runs Java tests"] -->|Tests pass| BUILD

    subgraph DOCKER["Docker · 5 Dockerfiles"]
        direction LR
        BUILD["Build Images"]
        BUILD --> JAVA["Java Services<br/>Maven: -DskipTests<br/>Runtime: JRE"]
        BUILD --> FRONTEND["Frontend<br/>Build: Vite<br/>Runtime: Nginx"]
    end

    JAVA --> COMPOSE
    FRONTEND --> COMPOSE

    COMPOSE["Docker Compose<br/>docker-compose.yml<br/>Tag: latest"]
    COMPOSE -.-> NOTE["latest: local development<br/>Kind: pinned versions"]

    classDef primary fill:#E8F1FF,stroke:#2563EB,color:#172554,stroke-width:2px
    classDef runtime fill:#ECFDF5,stroke:#059669,color:#064E3B,stroke-width:2px
    classDef compose fill:#FFF7ED,stroke:#EA580C,color:#7C2D12,stroke-width:2px
    classDef note fill:#F8FAFC,stroke:#64748B,color:#334155,stroke-dasharray:5 5

    class CI,BUILD primary
    class JAVA,FRONTEND runtime
    class COMPOSE compose
    class NOTE note
```

- Five Dockerfiles + `docker-compose.yml`  
- Java tests are **not** run inside the image (`-DskipTests`); CI runs them first  
- Frontend production container is Nginx, not Vite  
- Compose tags **`latest`** — development convenience, not the Kind pin  

### Demo checkpoint

```bash
docker compose up -d --build
docker compose ps
docker compose logs -f backend
```

Confirm that the containers share `capsule-net`, the frontend is served by Nginx, and the backend can reach MongoDB and its dependent services.

---

## 5. Jenkins and GitHub Actions

### Jenkins CI/CD Pipeline

```mermaid
flowchart LR
    A["GitHub<br/>Source Code"] --> B["Checkout"]
    B --> C["Validate<br/>Tools"]
    C --> D["Backend Tests<br/>Unit + Integration"]
    D --> E["Frontend<br/>Test + Build"]
    E --> F["Build<br/>Docker Images"]
    F --> G["Push Images<br/>to Nexus"]

    classDef source fill:#E8F1FF,stroke:#2563EB,color:#172554,stroke-width:2px
    classDef test fill:#ECFDF5,stroke:#059669,color:#064E3B,stroke-width:2px
    classDef build fill:#FFF7ED,stroke:#EA580C,color:#7C2D12,stroke-width:2px

    class A,B,C source
    class D,E test
    class F,G build
```

## 6. Nexus image storage

### Nexus Artifact Repository
Nexus is our private Docker image repository. After Jenkins successfully tests and builds the application, it pushes the Docker images to Nexus. Instead of rebuilding the application every time, Kubernetes simply pulls the required images from Nexus and deploys them. This makes deployments faster, consistent, and version-controlled.

### Why the registry matters

An image in Nexus is a named, retrievable build result. Kubernetes does not need to rebuild source code; it pulls the image selected by the Deployment manifest. The registry credential is supplied through a Kubernetes Secret.

```mermaid
flowchart LR
    GitHub --> Jenkins
    Jenkins --> Nexus
    Nexus --> Kubernetes

    style GitHub fill:#2563EB,color:#fff
    style Jenkins fill:#059669,color:#fff
    style Nexus fill:#EA580C,color:#fff
    style Kubernetes fill:#7C3AED,color:#fff
```
---

## 7. Kubernetes runtime

Kubernetes keeps our microservices running, scales them when needed, and automatically recovers from failures.
Kubernetes is a container orchestration platform. It automatically deploys, manages, scales, and recovers containerized applications. Instead of manually starting and monitoring containers, Kubernetes handles that for us.

In our Return & Refund Platform, all services run inside a Kubernetes cluster. Users access the application through the frontend service. We maintain two frontend replicas for better availability.

```mermaid
flowchart TB

    USER["Users"] --> INGRESS["Kubernetes Service"]

    subgraph CAPSULE["capsule namespace"]
        FE["Frontend ×2"]
        BE["Backend ×2<br/>HPA 2-5"]
        NT["Notification ×1"]
        AU["Audit ×1"]
        FB["Feedback ×1"]
        DB[("MongoDB ×1")]
    end

    INGRESS --> FE
    FE --> BE
    BE --> NT
    BE --> AU
    BE --> FB
    BE --> DB
    NT --> DB
    AU --> DB
    FB --> DB

    style USER fill:#2563EB,color:#fff
    style INGRESS fill:#0891B2,color:#fff

    style FE fill:#10B981,color:#fff
    style BE fill:#F59E0B,color:#fff
    style NT fill:#8B5CF6,color:#fff
    style AU fill:#EC4899,color:#fff
    style FB fill:#6366F1,color:#fff
    style DB fill:#DC2626,color:#fff
```

  ### Kubernetes responsibilities

  | Capability | Demonstrated by |
  |---|---|
  | Scheduling | Pods are placed and restarted by the cluster |
  | Availability | Frontend and backend run with multiple replicas |
  | Health | Readiness/liveness probes control traffic |
  | Configuration | ConfigMaps and Secrets keep settings outside images |
  | Scaling | Backend HPA targets a replica range of 2-5 |

---

## 8. End-to-end Kind path

```mermaid
flowchart LR
  G[Git] --> A[Actions]
  G --> J[Jenkins]
  J --> X[Nexus]
  X --> H[Human apply]
  H --> K[Kind]
  K --> U[UI :30080]
```

1. Actions must pass for the merge gate  
2. Jenkins Build Now  
3. Five images in Nexus  
4. Human applies Deployments  
5. Kind pulls with the registry secret  
6. Browser on `30080`

### Key takeaway

The same application moves through clear stages: tested source, immutable image, private registry, declared Kubernetes state, and observable runtime. This reduces environment drift and makes the deployment repeatable for the demo team.

