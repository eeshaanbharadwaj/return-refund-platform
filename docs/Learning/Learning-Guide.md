# Return & Refund Platform: Beginner Learning Guide

**Project:** CAP-19 Return & Refund Platform
**Audience:** Beginners, demo presenters, interview candidates, and knowledge-transfer participants

This guide explains the architecture and DevOps toolchain as it exists in this repository. Read it in order: first understand the application, then learn each technology, and finally follow one change from a developer commit to a monitored application.

## 1. The Big Picture

### 1.1 What problem does the application solve?

The platform manages an online-shopping return from the first request through inspection, refund decision, refund completion, and customer feedback. It has four demo roles:

- **Customer:** creates and follows a return.
- **Warehouse inspector:** records an inspection.
- **Refund analyst:** approves or rejects a refund.
- **Operations user:** views analytics and feedback.

There is no real authentication system. The UI presents a role picker, so these roles are for demonstrating workflows rather than enforcing security.

### 1.2 Application architecture

The application is a small microservices system:

| Component | Technology | Port | Responsibility |
|---|---|---:|---|
| Frontend | React 19, TypeScript, Vite | 5173 in development, 80 in production | Role-based browser screens |
| Backend | Spring Boot 3.3.4, Java 17 | 8080 | Return and refund lifecycle |
| Notification service | Spring Boot | 8081 | Stores simulated email/SMS-style notifications |
| Audit service | Spring Boot | 8082 | Stores audit events and summaries |
| Feedback service | Spring Boot | 8084 | Accepts feedback after a completed refund |
| Database | MongoDB 7.0 | 27017 | Stores data in one logical database per service |

The backend is the main business API. It calls notification and audit services using direct synchronous REST calls. Feedback calls the backend to verify that a refund is complete. There is no message queue, API gateway, service mesh, Redis cache, or separate analytics service in the implemented system.

```mermaid
flowchart LR
    User[Customer, inspector, analyst, operations]
    Browser[React frontend]
    Proxy[Nginx reverse proxy in production]
    Backend[Backend API :8080]
    Notify[Notification service :8081]
    Audit[Audit service :8082]
    Feedback[Feedback service :8084]
    Mongo[(MongoDB 7.0)]

    User --> Browser --> Proxy
    Proxy --> Backend
    Proxy --> Notify
    Proxy --> Audit
    Proxy --> Feedback
    Backend --> Notify
    Backend --> Audit
    Feedback --> Backend
    Backend --> Mongo
    Notify --> Mongo
    Audit --> Mongo
    Feedback --> Mongo
```

### 1.3 A return journey through the application

```mermaid
sequenceDiagram
    actor Customer
    participant UI as React UI
    participant B as Backend
    participant N as Notification service
    participant A as Audit service
    participant DB as MongoDB
    participant F as Feedback service

    Customer->>UI: Submit return request
    UI->>B: POST /api/returns
    B->>DB: Save return with RECEIVED stage
    B->>N: Trigger return notification
    B->>A: Record audit event
    B-->>UI: Return created
    Customer->>UI: Later submit feedback
    UI->>F: POST /api/feedback
    F->>B: Check refund is completed
    F->>DB: Save feedback
    F-->>UI: Feedback accepted
```

### 1.4 Important terms before the tools

| Term | Beginner meaning | Example here |
|---|---|---|
| Source code | Human-written instructions | Java classes and React components |
| Build | Turn source code into something runnable | Maven creates a JAR; Vite creates frontend files |
| Artifact | A build output | A JAR, frontend `dist/` files, or Docker image |
| Image | A packaged application template | `capsule/backend:<commit-sha>` |
| Container | A running copy of an image | The backend process running in Docker |
| Cluster | Machines managed by Kubernetes | Local Kind cluster `capsule-cluster` |
| Metric | A numeric measurement over time | HTTP request count or JVM memory |

## 2. The Complete Delivery and Monitoring Flow

The requested high-level chain is:

```text
Developer -> GitHub -> Jenkins -> Nexus -> Docker Images -> Kubernetes -> Application -> Prometheus -> Grafana
```

In plain language:

1. A developer changes code and pushes a commit to GitHub.
2. Jenkins checks out that exact commit and runs tests and builds.
3. Jenkins packages the five application components as Docker images.
4. Jenkins pushes the images to Nexus, the project registry.
5. Kubernetes reads the image reference from a Deployment manifest and pulls the image from Nexus.
6. Kubernetes runs the containers as Pods and exposes stable Service names.
7. The application exposes health and Prometheus metrics through Spring Boot Actuator.
8. Prometheus periodically collects those metrics.
9. Grafana queries Prometheus and turns the metrics into charts and status panels.

```mermaid
flowchart LR
    Dev[Developer writes code]
    Git[GitHub repository]
    J[Jenkins pipeline]
    Tests[Tests and frontend validation]
    Build[Build five Docker images]
    Nexus[Nexus Docker registry]
    K[Kubernetes on Kind]
    App[Pods and Services]
    P[Prometheus]
    G[Grafana dashboard]

    Dev -->|commit and push| Git
    Git -->|checkout exact commit| J
    J --> Tests --> Build -->|push SHA tags| Nexus
    Nexus -->|image pull| K
    K --> App
    App -->|/actuator/prometheus| P -->|PromQL queries| G
```

### 2.1 What is really automated?

| Activity | Current implementation |
|---|---|
| Pull-request and `main` test gate | GitHub Actions in `.github/workflows/ci.yml` |
| Jenkins checkout, tests, image build, Nexus push | `Jenkinsfile`; started with manual **Build Now** |
| Applying application Kubernetes manifests | Manual `kubectl diff` and `kubectl apply` according to the runbook |
| Deploying Prometheus and Grafana | Ansible playbook `ansible/playbooks/monitoring.yml` |
| Monitoring data collection | Prometheus Kubernetes Deployment and ConfigMap |
| Dashboard visualization | Provisioned Grafana datasource and dashboard |
| Jenkins monitoring stage | Pending; it is not currently in the `Jenkinsfile` |

## 3. Docker: Containerization

### 3.1 What is Docker?

Docker packages an application with the files and runtime it needs into an **image**. A **container** is a running instance of that image.

- An image is like a read-only package or recipe.
- A container is the running process made from that package.
- A Dockerfile is the recipe used to build the image.

Docker is different from a full virtual machine. A container normally shares the host operating system kernel, so it is usually lighter and starts faster.

### 3.2 Why do we need it?

Without Docker, every machine would need compatible Java, Maven, Node, Nginx, MongoDB, configuration, and startup commands. That creates ÃƒÂ¢Ã¢â€šÂ¬Ã…â€œworks on my machineÃƒÂ¢Ã¢â€šÂ¬Ã‚Â problems.

Docker solves:

- Repeatable environments.
- Isolation between services.
- Simple local startup.
- A standard package that Jenkins and Kubernetes can use.

### 3.3 Real-world analogy

An image is a packed lunchbox containing the meal and utensils. A container is one lunchbox opened and being used. The kitchen can change, but the contents remain consistent.

### 3.4 How Docker is implemented here

The repository has five application Dockerfiles:

| Dockerfile | Build stage | Runtime stage |
|---|---|---|
| `backend/Dockerfile` | Maven with Temurin 17 | Temurin 17 JRE |
| `audit-service/Dockerfile` | Maven with Temurin 17 | Temurin 17 JRE Alpine |
|`notification-service/Dockerfile` | Maven with Temurin 17 | Temurin 17 JRE Alpine |
| `feedback-service/Dockerfile` | Maven with Temurin 17 | Temurin 17 JRE Alpine |
| `frontend/Dockerfile` | Node 20 builds the React app | Nginx 1.27 serves static files |

The Java Dockerfiles use a **multi-stage build**: Maven is needed to compile the JAR, but the final image only needs a Java runtime. The frontend is built once and then served by Nginx; Vite is not the production web server.

`docker-compose.yml` starts MongoDB and all five application containers on the `capsule-net` network. Inside that network, a service can reach another service by its Compose name, such as `http://backend:8080`.

```mermaid
flowchart TD
    Source[Service source code]
    Dockerfile[Dockerfile]
    Build[Build stage: Maven or Node]
    Runtime[Small runtime stage: JRE or Nginx]
    Image[Docker image]
    Container[Running container]
    Source --> Dockerfile --> Build --> Runtime --> Image --> Container
```

### 3.5 Project workflow diagram

```mermaid
flowchart LR
    Compose[docker compose up --build]
    Images[capsule/*:latest]
    Network[capsule-net]
    UI[Frontend on host :3000]
    APIs[Backend and services :8080, :8081, :8082, :8084]
    DB[(MongoDB :27017)]
    Compose --> Images --> Network
    Network --> UI
    Network --> APIs
    APIs --> DB
```

### 3.6 Demo talking points

- Show one Dockerfile and point out the build stage and runtime stage.
- Run `docker compose up --build` and show the six services.
- Explain that the browser uses host port `3000`, while Nginx listens on container port `80`.
- Show that service names such as `mongodb` and`notification-service` work because of Docker network DNS.
- Explain that Compose uses local `capsule/*:latest` images; Kubernetes uses registry images tagged with a commit SHA.

### 3.7 Interview questions and answers

**Q: What is the difference between an image and a container?**
**A:** An image is the packaged template; a container is a running instance of it.

**Q: Why use multi-stage Dockerfiles?**
**A:** Compilers and build tools are needed only while building. Leaving them out of the runtime image reduces unnecessary contents.

**Q: Why does the frontend use Nginx in production?**
**A:** Vite is a development/build tool. Nginx efficiently serves the generated static files and reverse-proxies `/api` requests.

**Q: Does Compose use Nexus?**
**A:** No. Compose builds or uses local `capsule/*:latest` images. Jenkins pushes registry images to Nexus for the Kubernetes path.

## 4. Jenkins: CI/CD Pipeline

### 4.1 What is Jenkins?

Jenkins is an automation server. A Jenkins pipeline is a repeatable list of stages that checks out code, runs commands, records results, and can publish build outputs.

**CI** means Continuous Integration: frequently build and test changes.
**CD** means Continuous Delivery or Deployment: prepare and release validated changes.

### 4.2 Why do we need it?

Without Jenkins, a person has to remember every test command, image build command, registry login, and tag. Jenkins makes the process repeatable and leaves a build log.

It solves:

- Forgotten validation steps.
- Inconsistent builds.
- Weak traceability between source and image.
- Manual, error-prone release packaging.

### 4.3 Real-world analogy

Jenkins is a factory quality inspector and dispatch worker. It checks the product, labels it with its batch number, and sends it to the warehouse. It does not currently drive the Kubernetes delivery truck in this project.

### 4.4 How Jenkins is implemented here

The root `Jenkinsfile` defines these stages:

```mermaid
flowchart TD
    Start[Manual Build Now]
    Checkout[Checkout and calculate 12-character Git SHA]
    Tools[Check Java, Maven, Node, npm, Docker]
    Unit[Unit tests for four Java modules]
    Integration[Integration tests with temporary Mongo on 27117]
    Frontend[Frontend npm ci, test, lint, build]
    Build[On main: build five images]
    Push[On main: push SHA and build tags to Nexus]
    Manual[Manual kubectl apply is outside Jenkinsfile]
    Start --> Checkout --> Tools --> Unit --> Integration --> Frontend
    Frontend -->|branch ends in main| Build --> Push -.-> Manual
```

Details:

- Java modules: `backend`, `audit-service`,`notification-service`, and `feedback-service`.
- Backend integration tests use a throwaway `mongo:7.0` container on host port `27117`, so they do not use the normal local MongoDB port `27017`.
- Frontend validation runs`npm ci`,`npm run test`,`npm run lint`, and`npm run build`.
- The image stages run only when the checked-out branch name ends in `main`.
- Five images are tagged using the first 12 characters of the Git commit and `build-<BUILD_NUMBER>`.
- Nexus credentials are referenced by Jenkins credential ID`nexus-credentials`; the password is not written in the pipeline.
- Kubernetes deployment is intentionally not an automated Jenkins stage yet.

GitHub Actions also exists. It runs tests for pushes and pull requests to `main`, but it does not build images or deploy. Jenkins repeats validation and adds image publication.

### 4.5 Demo talking points

- Open the root `Jenkinsfile` and walk through the stage names.
- Show the Git SHA becoming an image tag, for example `capsule/backend:471d33a150df`.
- Explain why integration tests use a temporary MongoDB port.
- Show the `main` branch condition before discussing image build and push.
- Show archived Maven Surefire reports after a build.
- Say clearly that `kubectl apply` is currently a reviewed manual step.

### 4.6 Interview questions and answers

**Q: Why test before building images?**
**A:** A failed test should prevent an image from being published as a deliverable.

**Q: Why tag images with a Git SHA?**
**A:** The tag connects a running image to an exact source commit and is safer to trace than only using `latest`.

**Q: Why are credentials referenced by ID?**
**A:** Jenkins stores the secret; the pipeline only asks Jenkins to inject it for the login command.

**Q: Is this full continuous deployment?**
**A:** Not yet. Jenkins builds and pushes images, but a human applies the Kubernetes manifests. The monitoring deployment is also run through Ansible.

## 5. Nexus: Artifact and Docker Repository

### 5.1 What is Nexus?

Sonatype Nexus Repository is a server for storing build outputs. It can store Maven artifacts, npm packages, and Docker images. In this project, the implemented Jenkins use is a **Docker hosted repository**.

Nexus is not the Docker engine and does not run the application. It stores images so another machine or cluster can pull them.

### 5.2 Why do we need it?

Jenkins and Kubernetes are different environments. Kubernetes should not depend on an image that exists only in Jenkins's local Docker cache.

Nexus solves:

- Central image storage.
- Image sharing between build and runtime environments.
- Authentication for publishing and pulling.
- Version lookup by commit or build tag.

### 5.3 Real-world analogy

Jenkins is the factory. Nexus is the warehouse with labeled shelves. Kubernetes is the store that orders a specific labeled package from the warehouse.

### 5.4 How Nexus is implemented here

The Jenkins pipeline logs into `localhost:8092` and pushes:

```text
localhost:8092/capsule/backend:<12-char-sha>
localhost:8092/capsule/backend:build-<build-number>
```

The same pattern is used for `audit-service`,`notification-service`, `feedback-service`, and `frontend`. The hosted repository is documented as `capsule-docker`, with the Nexus UI at `http://localhost:8091`.

Kubernetes runs inside Kind containers, so `localhost` would mean the Kubernetes node or Pod itself. Kind therefore reaches Nexus through its Docker-network address, for example `172.20.0.2:8092` in the latest local validation. This address is environment-specific and can change when the cluster is recreated; it must be discovered or configured rather than treated as a permanent production address.

The Kubernetes pull secret is named`nexus-registry-credentials`. It is created with `kubectl` and is not committed to Git. Nexus is not defined in `docker-compose.yml` or deployed by a Kubernetes manifest in this repository.

```mermaid
sequenceDiagram
    participant J as Jenkins
    participant D as Docker Engine
    participant N as Nexus registry
    participant K as Kind Kubernetes
    J->>D: Build capsule/backend:SHA
    J->>N: Login with Jenkins credential
    J->>N: Push image SHA tag
    K->>N: Pull image through registry secret
    K->>K: Start backend Pod
```

### 5.5 Demo talking points

- Show the `NEXUS_REGISTRY` and credential ID in `Jenkinsfile`.
- Show a commit-SHA image in the Nexus UI or registry search.
- Compare `localhost:8092` from Jenkins with the Kind-network address in Kubernetes manifests.
- Explain why the pull secret is created outside Git.
- Clarify that Maven JAR publication with `mvn deploy` is not implemented in this pipeline.

### 5.6 Interview questions and answers

**Q: Why not let Kubernetes use Jenkins's local image?**
**A:** Kubernetes may run on a different node. A registry provides a shared, addressable source for images.

**Q: Why are there two registry addresses?**
**A:** Jenkins runs from the host/WSL environment, while Kind reaches Nexus over the Docker network.

**Q: Why not use `latest` for Kubernetes?**
**A:** A commit tag identifies the exact build and makes rollback and investigation clearer. Compose still uses `latest` for local convenience.

## 6. Kubernetes: Container Orchestration

### 6.1 What is Kubernetes?

Kubernetes is a system that manages containers. You declare a desired state, such as ÃƒÂ¢Ã¢â€šÂ¬Ã…â€œkeep two backend Pods running,ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â and Kubernetes creates, monitors, replaces, and routes traffic to match that state.

### 6.2 Why do we need it?

Docker starts containers. Kubernetes manages many containers as an application.

It solves:

- Restarting failed containers.
- Stable service discovery and networking.
- Running replicas for availability.
- Rolling updates and rollback support.
- Resource-based scaling.
- Health-aware traffic routing.

### 6.3 Real-world analogy

Docker is a delivery van carrying one packaged service. Kubernetes is the operations manager of a warehouse: it keeps the requested number of vans available, replaces broken ones, and directs requests to healthy vans.

### 6.4 Core Kubernetes words

| Object | Simple meaning | Project example |
|---|---|---|
| Cluster | Kubernetes environment | Kind cluster `capsule-cluster` |
| Node | Machine controlled by Kubernetes | One local Kind control-plane node |
| Pod | Smallest running unit | Usually one application container here |
| Deployment | Desired replica and update rules | `k8s/deployments/backend-deployment.yaml` |
| Service | Stable DNS name and network endpoint | `backend:8080` inside namespace `capsule` |
| Namespace | Named workspace inside a cluster | `capsule` |
| ConfigMap | Non-secret configuration | Service URLs in `capsule-config` |
| Secret | Sensitive configuration | Mongo URIs and registry credentials |
| HPA | Horizontal Pod Autoscaler | Backend scales from 2 to 5 at 50% CPU |
| Probe | Health check | Actuator liveness and readiness endpoints |

### 6.5 How Kubernetes is implemented here

The application runs in the `capsule` namespace on Kind, Kubernetes in Docker. The five application Deployments pull images from Nexus. The committed topology uses two frontend replicas, two backend replicas, and one replica each for audit, notification, feedback, and MongoDB.

Services expose application NodePorts `30080` through `30084` to the local host. MongoDB is ClusterIP-only, so it is reachable by application Pods but is not published as a public host service.

The backend HPA can scale from 2 to 5 replicas with a 50% CPU target. Metrics Server supplies the CPU data for HPA; Prometheus supplies application history and Grafana visualization. These are related but different monitoring systems.

```mermaid
flowchart TB
    Browser[Browser]
    FrontendSvc[frontend Service :30080]
    FrontendPods[frontend Pods x2]
    BackendSvc[backend Service :30081]
    BackendPods[backend Pods x2 to x5]
    HPA[Backend HPA: CPU 50%]
    Other[notification, audit, feedback Services]
    Mongo[(MongoDB Pod)]
    Browser --> FrontendSvc --> FrontendPods
    FrontendPods --> BackendSvc --> BackendPods
    BackendPods --> Other
    BackendPods --> Mongo
    HPA -. adjusts replicas .-> BackendPods
```

### 6.6 Project workflow diagram

```mermaid
flowchart LR
    Manifest[k8s/deployments YAML]
    API[Kubernetes API]
    Deployment[Deployment controller]
    Pod[Healthy application Pods]
    Service[Stable Service DNS]
    Client[Browser or another service]
    Manifest --> API --> Deployment --> Pod
    Pod --> Service --> Client
```

### 6.7 Demo talking points

- Show a Deployment image line and the replica count.
- Show a Service name and explain why `http://notification-service:8081` works in-cluster.
- Show readiness and liveness paths under `/actuator/health`.
- Show the backend HPA and explain the separate Metrics Server dependency.
- Run `kubectl get pods -n capsule` and `kubectl get svc -n capsule`.
- Demonstrate that a Deployment update is rolling behavior, while `kubectl rollout undo` is the rollback mechanism.
- State that application manifest application is currently manual.

### 6.8 Interview questions and answers

**Q: What is the difference between a Pod and a Deployment?**
**A:** A Pod runs containers. A Deployment declares how many Pods should exist and manages updates and replacement.

**Q: What does readiness mean?**
**A:** A ready Pod can receive traffic. A not-ready Pod can be running but is temporarily removed from Service routing.

**Q: What does liveness mean?**
**A:** It tells Kubernetes whether a process is stuck or unhealthy enough to restart.

**Q: What is the difference between Metrics Server and Prometheus?**
**A:** Metrics Server provides lightweight current CPU/memory values, including data used by HPA. Prometheus stores time-series application metrics for queries and dashboards.

## 7. Prometheus: Metrics Collection

Prometheus is part of the monitoring half of the platform, even though it is not one of the five tools named in the original title.

### 7.1 What is it?

Prometheus is a time-series database and metrics collector. It repeatedly asks configured targets for metrics, labels the measurements, stores them, and lets users query them with PromQL.

### 7.2 Why do we need it?

Logs tell us what a process wrote. Metrics help us see behavior over time: traffic, errors, memory, and availability. Prometheus makes those numbers queryable for dashboards.

### 7.3 Real-world analogy

Prometheus is a meter reader visiting each service every 15 seconds, writing down the readings in a time-stamped notebook.

### 7.4 How it is implemented here

Each Java service includes `micrometer-registry-prometheus` and exposes:

```text
/actuator/prometheus
```

The Prometheus ConfigMap scrapes these Kubernetes Service targets every 15 seconds:

```text
backend:8080
audit-service:8082
notification-service:8081
feedback-service:8084
```

Prometheus runs in the `capsule` namespace and is available locally through port `30090` when port-forwarding is used. Persistent storage is configured by `prometheus-pvc.yaml`.

```mermaid
flowchart LR
    B[backend /actuator/prometheus]
    A[audit-service /actuator/prometheus]
    N[notification-service /actuator/prometheus]
    F[feedback-service /actuator/prometheus]
    P[Prometheus scrape jobs]
    Store[(Time-series storage)]
    Query[PromQL query]
    B --> P
    A --> P
    N --> P
    F --> P
    P --> Store --> Query
```

### 7.5 Demo talking points and interview questions

- Show one service's `/actuator/prometheus` endpoint.
- Show the target list in the Prometheus UI and point out `up` values.
- Explain that a 15-second scrape interval is configured in `prometheus-configmap.yaml`.
- Query `up{job="capsule-services"}` to show service availability.

**Q: Does Prometheus display dashboards?**
**A:** It can show query results, but Grafana is the dedicated visualization layer used here.

**Q: Does Prometheus autoscale the backend?**
**A:** No. The backend HPA uses Kubernetes Metrics Server for CPU scaling. Prometheus is for application metrics and history.

## 8. Grafana: Monitoring and Visualization

### 8.1 What is it?

Grafana is a dashboard application. It connects to data sources such as Prometheus and turns queries into graphs, statistics, and status panels.

### 8.2 Why do we need it?

Prometheus contains measurements, but raw queries are less useful during an incident or demo. Grafana puts the important measurements in one visual view.

It helps answer questions such as:

- Is each service available?
- Is request traffic increasing?
- Are HTTP 5xx errors occurring?
- Is JVM heap memory growing?

### 8.3 Real-world analogy

Prometheus is the measurement notebook. Grafana is the control-room wall that turns the notebook into readable gauges and charts.

### 8.4 How it is implemented here

Grafana is deployed by the monitoring Kubernetes manifests and Ansible playbook. Its provisioned datasource points to:

```text
http://prometheus:9090
```

The provisioned **Capsule Service Overview** dashboard contains:

- HTTP requests per second.
- HTTP 5xx rate.
- JVM heap memory used.
- Number of healthy services.

Grafana uses persistent storage and a Kubernetes Secret for the administrator password. The password is supplied through Ansible and is not stored in Git.

```mermaid
flowchart LR
    Apps[Four Spring Boot services]
    Prom[Prometheus]
    Datasource[Grafana Prometheus datasource]
    Dashboard[Capsule Service Overview]
    Presenter[Operator or demo audience]
    Apps -->|metrics endpoint| Prom --> Datasource --> Dashboard --> Presenter
```

### 8.5 Demo access and talking points

From WSL, use the project kubeconfig and port-forward commands from `Grafana_Implementation_Final.md`:

```bash
export KUBECONFIG=/tmp/capsule-kubeconfig
kubectl port-forward --address 0.0.0.0 -n capsule svc/prometheus 30090:9090
kubectl port-forward --address 0.0.0.0 -n capsule svc/grafana 30091:3000
```

Open:

- Prometheus: `http://localhost:30090`
- Grafana: `http://localhost:30091`
- Dashboard: `http://localhost:30091/d/capsule-overview/capsule-service-overview`

Demo sequence:

1. Open the dashboard and identify the four panels.
2. Perform a return request in the application.
3. Refresh or wait for the next scrape interval.
4. Explain that the request counter and service availability are measurements, not business records.
5. Show Prometheus as the datasource behind Grafana.

### 8.6 Interview questions and answers

**Q: Why use Grafana if Prometheus already has a UI?**
**A:** Grafana provides reusable, audience-friendly dashboards and can combine many queries into one view.

**Q: Where is the Grafana password?**
**A:** It is supplied as a Kubernetes Secret by Ansible; it is not committed to the repository.

**Q: What happens if a target is down?**
**A:** Prometheus records `up = 0` for that target, and the Grafana availability panel shows fewer healthy services.

## 9. One Change, End to End

Imagine a developer changes the refund decision response in `backend/`.

```mermaid
sequenceDiagram
    actor Dev as Developer
    participant GH as GitHub
    participant J as Jenkins
    participant Nx as Nexus
    participant K as Kubernetes
    participant B as Backend Pod
    participant P as Prometheus
    participant G as Grafana

    Dev->>GH: Commit and push code
    GH-->>J: Jenkins checks out selected commit
    J->>J: Run Maven and frontend tests
    J->>J: Build capsule/backend:SHA
    J->>Nx: Push SHA-tagged image
    Note over K: Reviewer updates image and applies Deployment
    K->>Nx: Pull SHA-tagged image
    K->>B: Start new Pod and run probes
    P->>B: Scrape /actuator/prometheus every 15 seconds
    G->>P: Query traffic, errors, memory, availability
    G-->>Dev: Display service dashboard
```

### 9.1 What the developer should explain

- The Git commit is the source identity.
- Jenkins is the validation and packaging worker.
- Nexus stores the portable image.
- Kubernetes controls the running copies and their health.
- Prometheus collects measurements from running Java services.
- Grafana presents those measurements for operations and demos.

### 9.2 What is not in this flow

- GitHub does not directly deploy the Kubernetes cluster in the current implementation.
- Jenkins does not run `kubectl apply` in the current `Jenkinsfile`.
- Nexus does not execute images; it only stores and serves them.
- Grafana does not store return requests; MongoDB stores business data.
- Prometheus does not replace MongoDB; it stores operational measurements.

## 10. A Practical Demo Script

1. **Start with the business:** ÃƒÂ¢Ã¢â€šÂ¬Ã…â€œThis platform manages a return from request to refund and feedback.ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â
2. **Show the architecture:** identify the React UI, backend, three supporting services, and MongoDB.
3. **Show Docker:** open `docker-compose.yml`; explain the shared network and host ports.
4. **Show Jenkins:** open `Jenkinsfile`; explain tests, the temporary MongoDB container, and SHA tags.
5. **Show Nexus:** explain that it is the warehouse for the images Jenkins publishes.
6. **Show Kubernetes:** open one Deployment and one Service; explain Pods, replicas, probes, and ConfigMaps.
7. **Show monitoring:** open the Prometheus targets and Grafana dashboard.
8. **Be precise about boundaries:** application deployment is manual after Jenkins, and the Jenkins monitoring stage is pending.

## 11. Fast Interview Summary

**How do the technologies work together?**
Docker packages each service. Jenkins tests and builds the packages. Nexus stores the Docker images. Kubernetes pulls and runs the images with replicas, networking, health checks, and scaling. Prometheus collects runtime metrics. Grafana visualizes those metrics.

**What is the one-sentence project explanation?**
> ÃƒÂ¢Ã¢â€šÂ¬Ã…â€œThe Return & Refund Platform is a React and Spring Boot microservices application packaged with Docker, validated and published by Jenkins to Nexus, run on a local Kind Kubernetes cluster, and monitored through Prometheus and Grafana.ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â

## 12. Useful Repository References

- [Architecture overview](../architecture/ARCHITECTURE.md)
- [Jenkins pipeline](../../Jenkinsfile)
- [Jenkins operations runbook](../devops/Jenkins_Operations_Runbook.md)
- [Docker and Kubernetes implementation](../devops/docker-k8s-Implementation_Final.md)
- [Grafana implementation report](../devops/Grafana_Implementation_Final.md)
- [Docker Compose stack](../../docker-compose.yml)
- [Kubernetes manifests](../../k8s/)
- [Monitoring Ansible playbook](../../ansible/playbooks/monitoring.yml)