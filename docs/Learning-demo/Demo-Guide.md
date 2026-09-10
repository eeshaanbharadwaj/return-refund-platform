# CAP-19 Return & Refund Platform

**Capstone Demo** — how the after-sales system is packaged, tested, stored, and run.


Before opening a browser, name the path:

| Path | UI | What is running |
|---|---|---|
| **Kind** | `http://localhost:30080` | Images from Nexus, pinned to a Git SHA |
| **Compose** | `http://localhost:3000` | Local `capsule/*:latest` |

These are two runtimes. Do not treat them as one pipeline.

---

## 1. What the platform is

One workspace for the return lifecycle.

```mermaid
flowchart LR
  C[Customer] --> I[Inspector] --> A[Analyst] --> O[Operations]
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

## 3. Why Docker, Kubernetes, Jenkins, and Nexus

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

---

## 4. Then vs now

| | Before | Now |
|---|---|---|
| Run | Many terminals | Compose or Kind |
| UI | Vite only | Nginx image + reverse proxy |
| Quality | When someone remembers | Actions + Jenkins, reports archived |
| Identity | Disk / floating `latest` | Commit SHA + Jenkins build number |
| Store | Developer Docker cache | Nexus |
| Heal / scale | Restart the process | Probes; backend HPA 2–5 at 50% CPU |
| Config | Edit properties on disk | ConfigMap URLs, Secret Mongo URIs |
| Release | None | Jenkins push → **reviewed** `kubectl apply` |

---

## 5. Docker and Compose

```mermaid
flowchart TB
  S[Source] --> B[Build: Maven or Node]
  B --> R[Run: JRE or Nginx]
```

- Five Dockerfiles + `docker-compose.yml`  
- Java tests are **not** run inside the image (`-DskipTests`); CI runs them first  
- Frontend production container is Nginx, not Vite  
- Compose tags **`latest`** — development convenience, not the Kind pin  

```mermaid
flowchart LR
  subgraph compose [Compose]
    UP[compose up] --> IMG[capsule/*:latest]
  end
  subgraph kind [Kind]
    J[Jenkins] --> NX[Nexus SHA]
    NX --> DEP[Deployments]
  end
```

---

## 6. Jenkins and GitHub Actions

```mermaid
flowchart TB
  G[Git main]
  G --> A[GitHub Actions]
  G --> J[Jenkins ci-cd-pipeline]
  A --> T[Tests only]
  J --> T2[Tests]
  T2 --> I[Images on main]
  I --> X[Nexus]
```

| | GitHub Actions | Jenkins |
|---|---|---|
| Trigger | Push / PR to `main` | Manual **Build Now** — no webhook |
| Tests | 4 Java modules + frontend test / lint / build | Same bars |
| Images | No | Yes, if branch is `main` |
| Kubernetes | No | **No** `kubectl` stage in the Jenkinsfile |

**Jenkins order:** checkout (12-char SHA) → toolchain → unit tests ×4 → integration tests on throwaway Mongo `27117` → frontend → `docker build` → `docker push`.

Timeout 45 minutes. No concurrent builds. Last 20 runs kept.

---

## 7. Nexus

```mermaid
flowchart LR
  J[Jenkins via localhost:8092] --> X[capsule-docker]
  K[Kind via 172.20.0.3:8092] --> X
```

- Jenkins authenticates with credential ID `nexus-credentials` (password not in Git)  
- Tags: `<12-char-sha>` and `build-<BUILD_NUMBER>`  
- Kind cannot use `localhost` (that would be the Pod). It uses Nexus on the **Kind Docker network**  
- Cluster pull secret `nexus-registry-credentials` is created with kubectl — **not committed**  
- MongoDB is still Docker Hub `mongo:7.0`  
- Registry is **HTTP** (local lab, not production TLS)

Compose does **not** use Nexus.

---

## 8. Kubernetes

Cluster `capsule-cluster` · namespace `capsule`.

```mermaid
flowchart TB
  subgraph ns [capsule]
    FE[frontend ×2]
    BE[backend ×2 · HPA 2–5]
    NT[notify ×1]
    AU[audit ×1]
    FB[feedback ×1]
    DB[mongodb ×1]
  end
```

- Actuator liveness / readiness on Java services  
- Frontend rolling update: max surge 1, max unavailable 0  
- ConfigMap: in-cluster service URLs  
- Secret: MongoDB URIs  
- HPA: **backend only**, 50% CPU, min 2, max 5  
- After Jenkins: confirm Nexus → pin SHA on Deployments → `kubectl diff` → `kubectl apply` → smoke UI and Actuator  

Rollback command is documented. A formal rollback **drill** is still pending.

---

## 9. End-to-end (Kind path)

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

