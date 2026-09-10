# Jenkins Implementation Plan

> **Project:** CAP-19 Return & Refund Platform  
> **Environment:** WSL Ubuntu, Docker, Kind Kubernetes  
> **Plan status:** Analysis complete; Jenkins implementation not started  
> **Rule:** Only one implementation step may be executed after explicit approval. The plan must be updated after each approved step before the next approval request.

## 1. Status Legend and Approval Contract

| Status | Meaning |
|---|---|
| `Done` | Verified from the repository or completed with evidence. |
| `In Progress` | The single currently approved implementation step is being executed. |
| `Pending` | Not started and requires approval before execution. |

### Execution control

1. This document is the only artifact created in this planning step.
2. No Jenkinsfile, Jenkins server configuration, Dockerfile, Kubernetes manifest, application source, dependency file, or existing workflow is changed by creating this plan.
3. Before each implementation step, the owner must approve that step by its number.
4. Only the approved step may be executed. The step is marked `In Progress` before work begins and `Done` only after its validation evidence is recorded here.
5. If validation fails, the step remains `In Progress` or is returned to `Pending`; later steps do not start.

## 2. Verified Current-State Analysis

### 2.1 Repository structure

The repository is a single Git root containing five deployable application services, infrastructure, tests, documentation, and a current GitHub Actions workflow:

| Area | Verified contents | Delivery relevance |
|---|---|---|
| `backend/` | Spring Boot core Return and Refund REST API, Maven build, Java tests, Dockerfile | Main API image and unit/integration test target |
| `audit-service/` | Spring Boot audit microservice, Maven build, tests, Dockerfile | Audit image and test target |
| `notification-service/` | Spring Boot notification microservice, Maven build, tests, Dockerfile | Notification image and test target |
| `feedback-service/` | Spring Boot feedback microservice, Maven build, tests, Dockerfile | Feedback image and test target |
| `frontend/` | React/TypeScript/Vite application, npm lockfile, Vitest configuration, Dockerfile, Nginx proxy | Frontend lint, test, build, and image target |
| `k8s/` | Kind cluster config, Deployments, Services, ConfigMap, Secret, HPA, metrics-server manifest | Deployment and smoke-test target |
| `scripts/` | `complete-refund.js` utility | Candidate for documented/manual workflow use; not currently a declared build step |
| `.github/workflows/ci.yml` | Existing GitHub Actions CI | Existing quality behavior to preserve or deliberately replace |
| `docs/` | Requirements, architecture, testing, and Docker/Kubernetes roadmap | Source of project conventions and operational evidence |

The root `README.md` also mentions an optional `express-api/`, but that directory is not present in the attached repository structure and is not included in the current Compose or Kubernetes definitions. Jenkins must not build or deploy it unless it is added and approved later.

### 2.2 Technology and build stack

| Component | Verified technology | Current build command or mechanism |
|---|---|---|
| Java services | Java 17 target, Spring Boot 3.3.4, Spring Web, Spring Data MongoDB, Validation, Actuator, SpringDoc, Spring Boot Test | `mvn -B test`; Dockerfiles package with Maven and skip tests during image build |
| Backend persistence | MongoDB, separate logical database per service | MongoDB URI is environment-driven for backend, audit, notification, and feedback |
| Frontend | React 19.2.8, TypeScript ~6.0.2, Vite 8.2.0, Tailwind 4.3.3, Recharts, React Router 7.18.2 | `npm ci`, `npm run test`, `npm run lint`, `npm run build` |
| Container runtime | Multi-stage Docker builds; Maven services use Java 17 runtime images; frontend uses Node 20 build plus Nginx 1.27 runtime | `docker compose build` or individual `docker build` |
| Local orchestration | Docker Compose, six services including MongoDB | `docker compose up -d` |
| Kubernetes | Kind cluster `capsule-cluster`, namespace `capsule`, Deployments, NodePort Services, ConfigMap, Secret, backend HPA | `kubectl apply` against `k8s/` manifests |
| CI currently present | GitHub Actions | `.github/workflows/ci.yml` runs on pushes and pull requests to `main` |
| Jenkins currently present | No `Jenkinsfile`, Jenkins config, or Jenkins documentation was found | Jenkins implementation is pending |

### 2.3 Existing CI behavior to preserve

The current GitHub Actions workflow is the behavioral baseline for Jenkins:

- Four backend modules are tested through a matrix.
- Backend unit tests exclude `*IntegrationTest`; backend integration tests run separately against a MongoDB 7.0 service container.
- Java uses Temurin JDK 17 and Maven dependency caching.
- Frontend uses Node.js 20, `npm ci`, Vitest, ESLint, and Vite build.
- Surefire reports are uploaded as artifacts even when tests fail.
- The workflow runs for pushes and pull requests targeting `main`.

Jenkins must reproduce this behavior before adding image publishing or Kubernetes deployment. Disabling an existing gate to make Jenkins green is not acceptable.

### 2.4 Docker setup

[docker-compose.yml](../docker-compose.yml) defines:

| Compose service | Image/build context | Host port | Runtime dependency |
|---|---|---:|---|
| `mongodb` | `mongo:7.0` | `27017` | Persistent named volume and health check |
| `notification-service` | `./notification-service` | `8081` | MongoDB healthy |
| `audit-service` | `./audit-service` | `8082` | MongoDB healthy |
| `feedback-service` | `./feedback-service` | `8084` | MongoDB healthy |
| `backend` | `./backend` | `8080` | MongoDB healthy, notification and audit started |
| `frontend` | `./frontend` | `3000` | Backend started; Nginx proxies API paths |

Important Docker facts:

- Backend Docker build uses Maven dependency prefetch and a Java 17 JRE runtime.
- Audit, notification, and feedback use Maven multi-stage builds and Java 17 Alpine runtime images.
- Frontend uses `npm ci`, Vite production build, and Nginx.
- The frontend Nginx configuration proxies `/api/returns` and `/api/analytics` to `backend`, `/api/audit-logs` to `audit-service`, `/api/notifications` to `notification-service`, and `/api/feedback` to `feedback-service`.
- Compose uses mutable image tags ending in `:latest`; Jenkins must use immutable commit/build tags for published artifacts.
- Compose image builds skip Maven tests inside Dockerfiles, so testing must happen in an earlier CI stage.

### 2.5 Kubernetes setup

The Kubernetes resources target the `capsule` namespace and are intended for Kind in WSL:

- `backend`: 2 replicas, port 8080, liveness/readiness Actuator probes, HPA minimum 2 and maximum 5.
- `frontend`: 2 replicas, port 80, rolling update with `maxUnavailable: 0`; the manifest currently uses `capsule/frontend:v1.0.3`.
- `audit-service`, `notification-service`, and `feedback-service`: 1 replica each, Actuator probes.
- `mongodb`: 1 replica, TCP liveness and `mongosh` readiness probe.
- Services expose the frontend and application APIs through NodePorts `30080` to `30084`; MongoDB is ClusterIP-only.
- `kind-config.yaml` maps those NodePorts to the WSL/host environment.
- Resource requests and limits are present on Deployments.
- Metrics Server is present for HPA support.

The image strategy is not yet registry-ready: application Deployments use local `capsule/*` images with `imagePullPolicy: IfNotPresent`, while the frontend is version-pinned and the other services use `:latest`. Jenkins must standardize image names, immutable tags, registry authentication, and the Kind image-loading or registry-access method before automated deployment.

### 2.6 Testing baseline and quality gaps

Verified test tooling:

- Java: JUnit 5, Mockito, MockMvc, Spring Boot Test, Maven Surefire.
- Backend integration tests require live MongoDB and are already separated in GitHub Actions.
- Frontend: Vitest with jsdom and Testing Library; `package.json` exposes `test`, `lint`, and `build` scripts.
- Existing testing documentation records a pre-existing feedback-service test failure involving a null `recentFeedback` list. Jenkins must report this baseline defect transparently and must not hide it with `|| true` or a reduced test command.
- Kubernetes manifest validation and Docker image startup smoke tests are identified gaps in the testing documentation.
- No production authentication is implemented; Jenkins credentials must not be confused with application user authentication.

## 3. Verified Issues and Decisions Required Before Automation

These are repository findings, not automatic changes:

| Finding | Evidence | Jenkins implication | Status |
|---|---|---|---|
| Kubernetes secret manifest contains MongoDB URIs in plaintext | `k8s/secrets/capsule-secret.yaml` | Do not publish or apply this file as the CI secret source; use Jenkins credentials or an external secret mechanism after approval | Pending decision |
| Application images use mutable `:latest` in Compose/Kubernetes | `docker-compose.yml`, most files under `k8s/deployments/` | Publish immutable tags such as commit SHA; update deployment references safely | Pending decision |
| Frontend image tag differs from other deployments | `k8s/deployments/frontend-deployment.yaml` uses `v1.0.3`; other app images use `latest` | Standardize tagging before deployment automation | Pending decision |
| Feedback service deployment injects `RETURN_SERVICE_URL`, but `application.properties` hardcodes `http://localhost:8080` | `feedback-service/src/main/resources/application.properties`, `k8s/deployments/feedback-deployment.yaml` | Jenkins must not claim a valid end-to-end deployment until this configuration path is verified or separately approved for correction | Pending verification |
| Existing docs say CI/CD is absent while `.github/workflows/ci.yml` exists | `docs/testing/Testing.md` versus `.github/workflows/ci.yml` | Use the workflow as the executable CI baseline and update documentation only in an approved documentation step | Pending documentation review |
| Backend references optional analytics port 8083, but no analytics service is defined | `backend/application.properties`, Compose, Kubernetes | Do not invent an analytics image or deployment; include only fallback/smoke verification | Done |
| There is no namespace manifest in `k8s/` | All current Kubernetes manifest directories | Jenkins must verify/create namespace as an explicitly controlled deployment prerequisite, not assume it exists | Pending decision |

## 4. Target Jenkins Architecture

The target is a Jenkins pipeline running in WSL Ubuntu and interacting with the same Docker engine and Kind cluster already used by the project.

```text
Git provider
    |
    v
Jenkins controller / agent in WSL Ubuntu
    |
    +-- JDK 17 + Maven -> Java unit and integration tests
    +-- Node.js 20 + npm -> frontend test, lint, and build
    +-- Docker CLI -> immutable images for 4 Java services + frontend
    +-- Registry credentials -> push approved images
    +-- kubectl + Kind context -> deploy to namespace capsule
    +-- smoke checks -> frontend, Actuator, and Kubernetes rollout status
```

Recommended internship-grade operating model:

- Use a Pipeline-as-Code `Jenkinsfile` committed at the repository root in a later approved step.
- Prefer a disposable Jenkins agent with the exact JDK 17, Maven, Node 20, Docker CLI, `kubectl`, and Kind tooling versions documented in the pipeline.
- Keep the Jenkins controller separate from build work where practical; do not run untrusted builds directly on the controller.
- Use pull request validation for test-only stages and a protected `main` branch for image publication/deployment.
- Keep Docker and Kubernetes credentials in Jenkins credential bindings, never in a Jenkinsfile or repository manifest.
- Use manual approval before the first deployment to a shared/staging cluster; production deployment is explicitly outside this initial WSL/Kind scope.

## 5. Required Prerequisites

| ID | Prerequisite | Why it is needed | Status |
|---|---|---|---|
| P-01 | Jenkins controller and agent reachable from WSL Ubuntu | Provides the execution environment | Pending |
| P-02 | JDK 17, Maven 3.9+, Node.js 20, npm, Docker CLI, `kubectl`, and Kind available to the Jenkins agent | Matches the repository’s tested toolchain and runtime assumptions | Pending |
| P-03 | Jenkins agent has permission to use the WSL Docker socket/daemon | Required for image builds and Compose smoke tests | Pending |
| P-04 | Jenkins agent can access the configured Kind cluster and `kubectl` context | Required for deployment and rollout checks | Pending |
| P-05 | Git provider webhook or polling policy selected | Determines how pushes and pull requests trigger Jenkins | Pending |
| P-06 | Container registry selected and repositories created for `backend`, `audit-service`, `notification-service`, `feedback-service`, and `frontend` | Required for reproducible Kubernetes image pulls | Pending |
| P-07 | Jenkins credentials created for Git, registry, and Kubernetes access | Enables authenticated operations without repository secrets | Pending |
| P-08 | Deployment environment selected: local Kind only, or a separately managed staging cluster | Defines the safety boundary for automated deployment | Pending |
| P-09 | Baseline feedback-service failure disposition agreed | Prevents Jenkins from silently changing the meaning of the current test gate | Pending |

## 6. Step-by-Step Implementation Roadmap

### Step 1 - Confirm Jenkins and WSL toolchain

**Status: Pending approval**

**Work:** Verify Jenkins agent labels, tool versions, Docker access, Kind cluster access, active Kubernetes context, namespace access, registry choice, and Git trigger choice. Record the command output as build evidence without changing the application.

**Why:** Jenkins cannot reproduce the current CI or deploy to Kind unless its execution environment can access the exact tools and sockets already used in WSL.

**Acceptance evidence:** A checklist showing `java -version`, `mvn -version`, `node --version`, `npm --version`, `docker version`, `kubectl version`, `kind version`, `kubectl config current-context`, and a read-only `kubectl get namespace capsule`.

### Step 2 - Define Jenkins credentials and trust boundaries

**Status: Pending approval**

**Work:** Create and document credential IDs for source control, container registry, and Kubernetes. Decide whether Kind is the only deployment target. Exclude `k8s/secrets/capsule-secret.yaml` from automated secret provisioning until its plaintext values are replaced or confirmed safe for the intended local-only environment.

**Why:** Credentials must be injected at runtime and masked in logs; the current repository Secret is not a suitable long-term CI secret source.

**Acceptance evidence:** Jenkins credential inventory containing IDs and scopes only, with no secret values in the repository or console log.

### Step 3 - Add Jenkins Pipeline as Code

**Status: Pending approval**

**Work:** Add a root `Jenkinsfile` with declarative stages, `disableConcurrentBuilds`, timeout, timestamps, pipeline log retention, clean workspace behavior, and branch/PR conditions. The first version must implement validation only and must not deploy.

**Why:** Pipeline-as-Code keeps delivery behavior reviewable beside the application and creates a controlled transition from the existing GitHub Actions workflow.

**Acceptance evidence:** Jenkins loads the pipeline from source and executes a no-deploy validation run on a branch or pull request.

### Step 4 - Implement Java validation stages

**Status: Pending approval**

**Work:** Reproduce the existing four-module matrix behavior. Run backend unit tests excluding `*IntegrationTest`, run backend integration tests against a MongoDB 7.0 service/container, run all tests for audit, notification, and feedback services, and archive every `target/surefire-reports` directory.

**Why:** This preserves the current CI contract and catches regressions before any image is built.

**Acceptance evidence:** Jenkins test results and archived Surefire reports for every module, with failures visible and non-zero status preserved.

### Step 5 - Implement frontend validation stages

**Status: Pending approval**

**Work:** Run `npm ci`, `npm run test`, `npm run lint`, and `npm run build` from `frontend/`; archive relevant reports and the build output only where needed for diagnostics.

**Why:** The frontend is a separately built deployable unit and the existing GitHub Actions workflow treats these checks as merge gates.

**Acceptance evidence:** Jenkins records test, lint, and build status independently and fails the stage on any command failure.

### Step 6 - Add quality and dependency checks

**Status: Pending approval**

**Work:** Select tools that are actually approved and support the repository: Maven dependency audit, npm audit policy, secret scanning, Dockerfile/container scanning, and optionally a SonarQube/SonarCloud quality gate. Start with report-only mode where baseline defects require triage; promote agreed checks to blocking gates.

**Why:** Security and quality checks should be explicit and reproducible rather than hidden in ad hoc scripts. The project has no current Sonar or vulnerability configuration, so tool selection must be approved before adding it.

**Acceptance evidence:** Versioned tool configuration, published reports, documented severity thresholds, and an agreed treatment for existing findings.

### Step 7 - Build and tag Docker images

**Status: Pending approval**

**Work:** Build the five application images from the existing Dockerfiles after tests pass. Tag each image with the immutable Git commit SHA and Jenkins build number; optionally add a human release tag only for approved releases. Do not use `latest` as the deployment identifier.

**Why:** Immutable tags make deployments traceable and make rollback deterministic. Existing Dockerfiles intentionally skip tests, so this stage depends on Steps 4 and 5.

**Acceptance evidence:** Five image digests, image names/tags, Docker build logs, and a mapping from commit SHA to every published image.

### Step 8 - Push images to the selected registry

**Status: Pending approval**

**Work:** Authenticate using a Jenkins credential binding, push only images from approved branches/tags, and verify the registry contains all five immutable images. Never print the registry token.

**Why:** Kubernetes cannot reliably pull developer-local `capsule/*` images in a clean agent or remote cluster. A registry creates a reproducible promotion boundary.

**Acceptance evidence:** Registry digests, successful authenticated push, and a log proving credentials were masked.

### Step 9 - Make Kubernetes deployment image references release-safe

**Status: Pending approval**

**Work:** Choose one approved mechanism: `kubectl set image` with the five immutable tags, a Kustomize image override, or a Helm values override. Keep the checked-in base manifests reusable. Resolve the frontend `v1.0.3` versus `latest` mismatch and define `imagePullSecrets` if the registry is private.

**Why:** The current manifests use local image assumptions and inconsistent tags. A controlled override avoids permanently baking a build-specific tag into source and supports promotion.

**Acceptance evidence:** Rendered manifests show the exact five image digests/tags; `kubectl diff` is reviewed before apply.

### Step 10 - Deploy to Kind Kubernetes

**Status: Pending approval**

**Work:** Validate manifests, ensure the `capsule` namespace and required non-secret ConfigMap exist, provision secrets through the approved credential path, apply resources in dependency order, and wait for Deployments to become available. Do not apply plaintext secret values from source control.

**Why:** Deployment ordering and secret handling are the main boundary between a green build and a working application. MongoDB and configuration must be available before service rollouts are considered valid.

**Acceptance evidence:** `kubectl apply`/diff output, rollout status for each Deployment, `kubectl get pods,svc -n capsule`, and no leaked credentials.

### Step 11 - Run post-deployment smoke tests

**Status: Pending approval**

**Work:** Check the frontend NodePort, backend Actuator health, service health endpoints, and a non-destructive API request through the frontend reverse proxy. Confirm backend-to-audit/notification behavior and feedback-to-backend routing where the existing application contract permits.

**Why:** Pod readiness proves process health, not that routing and inter-service calls work through the deployed topology.

**Acceptance evidence:** HTTP status/body assertions, service and pod status, and captured failure diagnostics if a check fails.

### Step 12 - Add promotion approval and rollback

**Status: Pending approval**

**Work:** Add a manual approval before deployment to the shared target. Record the previously deployed image tags/digests. Use `kubectl rollout undo deployment/<name> -n capsule` for a failed rollout, or reapply the previous immutable image set. Retain Jenkins build metadata and Kubernetes change cause.

**Why:** The existing Kubernetes Deployments use rolling updates and the roadmap documents rollback, but Jenkins needs an auditable release decision and a known-good image set.

**Acceptance evidence:** A controlled test rollback in Kind, successful rollout status after rollback, and a documented recovery command for each application Deployment.

### Step 13 - Document operations and retire or coexist with GitHub Actions

**Status: Pending approval**

**Work:** Document the Jenkins URL/job, trigger policy, required credentials by ID, WSL prerequisites, build parameters, artifact locations, deployment URLs, troubleshooting, and rollback. Decide whether GitHub Actions remains the pull-request gate, is replaced by Jenkins, or runs as a deliberately non-overlapping check.

**Why:** Two CI systems can duplicate deployments or create conflicting status signals unless ownership is explicit.

**Acceptance evidence:** Updated operator documentation and an agreed single source of truth for merge and deployment gates.

## 7. Proposed Pipeline Stage Order

The eventual pipeline should follow this order and stop on failure:

1. Checkout and identify commit/build metadata.
2. Validate toolchain and workspace.
3. Java unit tests and Surefire publication.
4. MongoDB-backed backend integration tests.
5. Frontend install, tests, lint, and build.
6. Quality, dependency, secret, and container checks.
7. Build five immutable Docker images.
8. Push images to the approved registry on approved branches/tags.
9. Render and validate Kubernetes manifests.
10. Manual approval for shared-environment deployment.
11. Apply images/configuration to `capsule` and wait for rollouts.
12. Run smoke tests and publish deployment evidence.
13. Mark release successful or execute the approved rollback procedure.

Pull requests should stop after validation and reporting. Image push and Kubernetes deployment should be restricted to protected branches or explicitly approved release tags.

## 8. Credential and Secret Management

Required Jenkins credential categories:

| Credential | Jenkins type | Use | Must not be stored in |
|---|---|---|---|
| Source control read/write token or SSH key | Username/password or SSH key | Checkout and webhook operations | `Jenkinsfile`, `.env`, YAML |
| Container registry credential | Username/password or token | Login and image push/pull | Image tag or repository files |
| Kubernetes access | kubeconfig file or service-account token | `kubectl diff/apply/rollout` | Repository `k8s/secrets/` |
| Application MongoDB values | Secret text/file or external secret provider | Runtime deployment configuration | Git history and console logs |

Rules:

- Use `withCredentials` or the equivalent Jenkins binding and allow Jenkins to mask values.
- Do not echo environment variables containing secrets.
- Use least-privilege registry and Kubernetes identities.
- Separate local Kind credentials from any future shared/staging credentials.
- Rotate credentials independently of application releases.
- Treat the current plaintext MongoDB URIs in `k8s/secrets/capsule-secret.yaml` as a repository hygiene issue to resolve under an approved step.

## 9. Docker Image Strategy

The initial target is five images: `backend`, `audit-service`, `notification-service`, `feedback-service`, and `frontend`. MongoDB remains the upstream `mongo:7.0` dependency and is not rebuilt by Jenkins.

Recommended tag format:

```text
<registry>/<namespace>/<service>:<git-commit-sha>
```

Optional release aliases may be added after approval, but Kubernetes deployment must use the immutable SHA tag or digest. Jenkins should build after tests, push once, and pass the exact image references to Kubernetes. It should not run `docker compose up` as a substitute for a registry-backed deployment.

## 10. Kubernetes Deployment and Rollback Strategy

### Deployment

- Render the final manifests before applying them.
- Validate YAML and Kubernetes schema where a selected tool is available.
- Ensure namespace, ConfigMap, secret source, and registry pull configuration are ready.
- Deploy MongoDB and configuration first, then supporting services, backend, and frontend; use readiness and rollout checks rather than fixed sleeps.
- Keep `imagePullPolicy` and image tags consistent with the selected local Kind or registry strategy.
- Preserve resource requests/limits, probes, rolling update settings, and backend HPA unless an approved change says otherwise.

### Rollback

- Store the previous image tag/digest in Jenkins build metadata.
- On failed rollout or failed smoke test, stop promotion and report the failing Deployment.
- Roll back only the affected Deployment when possible using `kubectl rollout undo` or reapply the previous immutable tag.
- Re-run readiness and smoke checks after rollback.
- Do not delete MongoDB data or run `docker compose down` as a Kubernetes rollback operation.

## 11. Completion Criteria

The Jenkins implementation is complete only when all of the following are true:

- The pipeline is stored in source control and is reproducible on the WSL Jenkins agent.
- Existing Java and frontend CI behavior remains enforced.
- Reports are retained for tests and quality checks.
- Five application images are traceable to a commit and stored in the approved registry.
- Kubernetes manifests deploy those exact images without plaintext CI secrets.
- Rollouts, health checks, and frontend/API smoke tests pass.
- A tested rollback returns the cluster to a known-good image set.
- Jenkins ownership does not conflict with the existing GitHub Actions workflow.
- Every roadmap step in this document has recorded evidence and was approved before execution.

## 12. Current Plan Progress

| Step | Description | Status | Evidence / next action |
|---:|---|---|---|
| 0 | Read-only repository and deployment analysis | `Done` | Evidence gathered from source, build files, Dockerfiles, Compose, Kubernetes manifests, tests, and `.github/workflows/ci.yml`. |
| 1 | Confirm Jenkins and WSL toolchain | `Done` | WSL Ubuntu 26.04 verified; Java 21, Maven 3.9.12, Node 22.23.2 (upgraded from 20 due to jsdom incompatibility), Docker 29.8.0, kubectl v1.37.0, kind v0.34.0 all installed/confirmed; `kubectl get namespace capsule` returned `Active`. |
| 2 | Define Jenkins credentials and trust boundaries | `Done` | Credential IDs `github-credentials` and `nexus-credentials` created (Username/password, no secret values in repo or console log); Kind confirmed as the only deployment target; `k8s/secrets/capsule-secret.yaml` excluded from automated provisioning — a separate `nexus-registry-credentials` Kubernetes Secret is provisioned directly via `kubectl`, not from source. |
| 3 | Add Jenkins Pipeline as Code | `Done` | Root `Jenkinsfile` committed to `main`/`develop`; Jenkins job `ci-cd-pipeline` loads it via "Pipeline script from SCM"; `disableConcurrentBuilds`, `timestamps`, 45-min timeout, and 20-build log retention configured. |
| 4 | Implement Java validation stages | `Done` | All 4 modules unit tested (backend excludes `*IntegrationTest`); backend integration tests run against a throwaway `mongo:7.0` container; Surefire reports archived every run (Jenkins build #3-#5 evidence). |
| 5 | Implement frontend validation stages | `Done` | `npm ci`, `npm run test`, `npm run lint`, `npm run build` all run as independent commands in the "Frontend Validation" stage; build output archived. |
| 6 | Add quality and dependency checks | `Deferred` | Not implemented in this pass; no Sonar/dependency-audit tooling was approved or added. Revisit as a follow-up if required. |
| 7 | Build and tag Docker images | `Done` | All 5 images (`backend`, `audit-service`, `notification-service`, `feedback-service`, `frontend`) built and tagged with both the 12-char commit SHA and `build-<BUILD_NUMBER>`; Docker DNS issue (corporate DNS unreachable inside containers) fixed by adding public DNS to the daemon config. |
| 8 | Push images to registry | `Done` | Registry selected: self-hosted **Nexus Repository OSS** (Docker hosted repo `capsule-docker` on `localhost:8092`). All 5 images pushed and confirmed via Nexus search API (Jenkins build #5); credentials masked in console log via `withCredentials`. |
| 9 | Make Kubernetes image references release-safe | `Done` | All 5 Deployments updated to reference `172.20.0.3:8092/capsule/<service>:<commit-sha>` with `imagePullPolicy: Always` and `imagePullSecrets: nexus-registry-credentials`; frontend `v1.0.3` vs `latest` mismatch resolved — all services now share one commit-SHA tag. |
| 10 | Deploy to Kind Kubernetes | `Done` | Namespace/ConfigMap verified present; registry made reachable from Kind via `docker network connect kind nexus` + containerd `hosts.toml`; manifests validated (`--dry-run=client`) and reviewed (`kubectl diff`) before apply; all 5 Deployments show `READY == DESIRED`; probe timing issue (JVM startup vs liveness timeout under CPU contention) found and fixed with explicit approval. |
| 11 | Run post-deployment smoke tests | `Done` | Frontend NodePort and all 4 service Actuator health endpoints return `200`; frontend reverse-proxy to backend and audit APIs verified with real data; backend logs show no inter-service connection errors. |
| 12 | Add promotion approval and rollback | `Pending` | Not yet implemented; `kubectl rollout undo` procedure is documented in the operations runbook but has not been exercised as a tested drill. |
| 13 | Document operations and CI ownership | `Done` | `docs/devops/Jenkins_Operations_Runbook.md` created; CI ownership decided as split: GitHub Actions remains the PR/merge test gate, Jenkins owns build+push+deploy (manual trigger only, no webhook). |