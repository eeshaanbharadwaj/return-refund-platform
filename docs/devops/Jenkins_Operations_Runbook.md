# Jenkins Operations Runbook

> **Project:** CAP-19 Return & Refund Platform
> **Scope:** Operating the Jenkins CI/CD pipeline, Nexus registry, and Kind Kubernetes deployment implemented per `docs/Jenkins_Implementation_Plan.md`.
> **Audience:** Anyone who needs to trigger, monitor, troubleshoot, or recover the pipeline.

## 1. CI Ownership Policy

Two CI systems exist in this repository. Their responsibilities are split and must not overlap:

| System | Responsibility | Trigger |
|---|---|---|
| **GitHub Actions** (`.github/workflows/ci.yml`) | Pull-request / merge test gate only: backend unit + integration tests, frontend test/lint/build. Does **not** build images or deploy. | Push/PR to `main` |
| **Jenkins** (`Jenkinsfile`, job `ci-cd-pipeline`) | Full delivery pipeline: everything GitHub Actions does, plus Docker image builds, Nexus registry push, and Kubernetes deployment to the local Kind cluster. | Manual (**Build Now**) — no webhook configured |

**Do not** disable GitHub Actions — it remains the required merge gate for pull requests. Jenkins is the deployment authority for anything beyond test validation. If both are ever changed to run on the same trigger, GitHub Actions must not attempt image publishing or deployment to avoid duplicate/conflicting releases.

## 2. Environment Map

| Component | URL / Location | Notes |
|---|---|---|
| Jenkins controller | http://localhost:8080 (WSL Ubuntu) | Security **disabled** (Unsecured authorization + None realm) for this local/internship setup. Re-enable before any shared/multi-user use. |
| Jenkins job | `ci-cd-pipeline` | Simple Pipeline job (not Multibranch). Branch: `*/main`. Script path: `Jenkinsfile`. |
| Nexus Repository OSS | http://localhost:8091 (UI) | `admin` / `Nexus@12345`. Rotate this password if this environment is ever exposed beyond localhost. |
| Nexus Docker registry | `localhost:8092` (from WSL host) / `172.20.0.3:8092` (from inside the `kind` Docker network) | Hosted repo name: `capsule-docker`. Plain HTTP — registered as an insecure registry on the Docker daemon and as an HTTP host in Kind's containerd config. |
| Kind cluster | context `kind-capsule-cluster`, cluster name `capsule-cluster` | Single control-plane node. Namespace: `capsule`. |
| Application URLs (via Kind NodePorts) | Frontend `http://localhost:30080`, Backend `http://localhost:30081`, Notification `http://localhost:30082`, Audit `http://localhost:30083`, Feedback `http://localhost:30084` | Mapped in `k8s/kind-config.yaml`. |

## 3. Jenkins Credentials Inventory

| Credential ID | Type | Used for |
|---|---|---|
| `github-credentials` | Username with password (GitHub PAT) | Checkout of `Jenkinsfile` and source from `https://github.com/eeshaanbharadwaj/return-refund-platform.git` |
| `nexus-credentials` | Username with password | `docker login localhost:8092` in the "Push Images to Nexus" stage |

No secret values are stored in the `Jenkinsfile`, repository YAML, or console output — the Jenkinsfile uses `withCredentials` and Jenkins masks the password (`****`) in logs. Kubernetes registry access uses a separate `nexus-registry-credentials` **Kubernetes Secret** (docker-registry type) provisioned directly via `kubectl` in the `capsule` namespace — it is **not** committed to source control and is independent of the Jenkins credential store.

## 4. Build Parameters and Triggers

- No build parameters are defined; every run builds and tests the full stack.
- Trigger: **manual only** ("Build Now" in the Jenkins UI). No GitHub webhook and no SCM polling is configured, per explicit decision to avoid exposing local Jenkins via a public tunnel.
- Concurrent builds are disabled (`disableConcurrentBuilds()`), pipeline timeout is 45 minutes, and console logs are timestamped with the last 20 builds retained.

## 5. Pipeline Stages (current `Jenkinsfile`)

1. Checkout & Metadata — resolves commit SHA from `env.GIT_COMMIT`
2. Toolchain Check — prints Java/Maven/Node/Docker versions for the build record
3. Backend Unit Tests (4 modules) — `backend`, `audit-service`, `notification-service`, `feedback-service`; backend excludes `*IntegrationTest`
4. Backend Integration Tests (MongoDB) — spins up a throwaway `mongo:7.0` container on port `27117`
5. Frontend Validation — `npm ci`, `npm run test`, `npm run lint`, `npm run build`
6. Build Docker Images — all 5 services, tagged `<commit-sha>` and `build-<BUILD_NUMBER>`; gated on `env.GIT_BRANCH` ending in `main`
7. Push Images to Nexus — logs in with `nexus-credentials`, pushes both tags for all 5 images, logs out

Surefire reports and the frontend `dist/` build output are archived for every run, including failures.

## 6. Artifact / Image Locations

| Service | Nexus image (from Kind) |
|---|---|
| backend | `172.20.0.3:8092/capsule/backend:<commit-sha>` |
| audit-service | `172.20.0.3:8092/capsule/audit-service:<commit-sha>` |
| notification-service | `172.20.0.3:8092/capsule/notification-service:<commit-sha>` |
| feedback-service | `172.20.0.3:8092/capsule/feedback-service:<commit-sha>` |
| frontend | `172.20.0.3:8092/capsule/frontend:<commit-sha>` |

The last successfully deployed commit SHA is `471d33a150df` (Jenkins build #5).

## 7. Deploying to Kind Manually (outside Jenkins)

Jenkins does not yet run the Kubernetes apply step automatically (this remains a manual, reviewed action per Step 10 of the plan). To promote a build after a successful Jenkins run:

```bash
# 1. Confirm the images exist in Nexus for the target commit SHA
curl -s -u admin:'Nexus@12345' "http://localhost:8091/service/rest/v1/search?repository=capsule-docker"

# 2. Update the image tag in each k8s/deployments/*.yaml (replace <commit-sha>)
#    Fields to update: spec.template.spec.containers[0].image

# 3. Review the diff before applying
kubectl diff -f k8s/deployments/

# 4. Apply
kubectl apply -f k8s/deployments/

# 5. Wait for rollout
kubectl rollout status deployment/backend -n capsule
kubectl rollout status deployment/audit-service -n capsule
kubectl rollout status deployment/notification-service -n capsule
kubectl rollout status deployment/feedback-service -n capsule
kubectl rollout status deployment/frontend -n capsule
```

**Prerequisite (one-time per Kind cluster recreation):** the Nexus registry must be reachable from the Kind node and trusted by containerd:

```bash
# Connect Nexus to the kind Docker network (only needed once, or after Nexus/Kind restart)
docker network connect kind nexus

# Find Nexus's IP on the kind network
docker inspect nexus --format '{{ (index .NetworkSettings.Networks .kind).IPAddress }}'

# Register it as an HTTP (insecure) registry inside the Kind node's containerd
docker exec capsule-cluster-control-plane mkdir -p /etc/containerd/certs.d/<nexus-ip>:8092
# Write /etc/containerd/certs.d/<nexus-ip>:8092/hosts.toml with:
#   server = "http://<nexus-ip>:8092"
#   [host."http://<nexus-ip>:8092"]
#     capabilities = ["pull", "resolve"]
docker exec capsule-cluster-control-plane systemctl restart containerd

# Create/refresh the Kubernetes pull secret
kubectl create secret docker-registry nexus-registry-credentials \
  --docker-server=<nexus-ip>:8092 --docker-username=admin --docker-password='Nexus@12345' \
  --namespace=capsule --dry-run=client -o yaml | kubectl apply -f -
```

## 8. Post-Deployment Smoke Checks

```bash
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:30080/                       # Frontend
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:30081/actuator/health        # Backend
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:30082/actuator/health        # Notification
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:30083/actuator/health        # Audit
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:30084/actuator/health        # Feedback
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:30080/api/returns            # Frontend -> Backend proxy
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:30080/api/audit-logs         # Frontend -> Audit proxy
```
All endpoints must return `200`. Also check `kubectl get pods -n capsule` for `Running`/`Ready` state and `kubectl logs deployment/backend -n capsule | grep -iE 'audit|notification|refused'` for inter-service call errors.

## 9. Rollback

See `docs/devops/docker-k8s-roadmap.md` and Step 12 of `Jenkins_Implementation_Plan.md` for the promotion/rollback procedure. In summary:

```bash
kubectl rollout undo deployment/<name> -n capsule
kubectl rollout status deployment/<name> -n capsule
```

Re-run the Section 8 smoke checks after any rollback.

## 10. Known Issues / Environment Notes

- **Java version deviation:** the WSL agent has OpenJDK 21 installed; the Maven POMs target Java 17. Builds succeed because Java 21 is backward-compatible with `--release 17`, but this is a documented deviation from the plan's original Java 17 baseline.
- **Node version deviation:** the plan originally specified Node 20 (matching GitHub Actions). Node 20 is incompatible with the frontend's `jsdom`/`vitest` versions (`webidl.util.markAsUncloneable is not a function`). The Jenkins agent uses **Node 22 LTS** instead. GitHub Actions still uses Node 20 — if GitHub Actions frontend tests start failing for the same reason, this should be revisited by pinning `jsdom`/`vitest` to Node-20-compatible versions or upgrading the GitHub Actions workflow to Node 22.
- **Docker DNS:** the WSL Docker daemon originally used the machine's corporate DNS server, which is unreachable from inside Docker's network namespace. Public DNS servers (`8.8.8.8`, `1.1.1.1`) were added to `/etc/docker/daemon.json`. Without this, Maven dependency downloads inside Docker builds fail with name-resolution errors.
- **CPU contention on startup:** running Jenkins, Nexus, and the Kind cluster simultaneously on one WSL VM causes slow JVM startup (~60-70s) under load. Liveness/readiness `initialDelaySeconds` for `audit-service`, `notification-service`, and `feedback-service` were increased (30s/20s -> 90s/60s, failureThreshold 3 -> 5) to avoid crash-loop restarts during startup contention. If this environment gets more CPU/RAM, these can be reduced back toward the original values.
- **Main branch history:** `main` was found to be a stale, single-service snapshot when this implementation began. It has been fast-forwarded to match `develop` (full 5-service project). Going forward, keep `main` and `develop` in sync via the same merge pattern used during this implementation.
- **Jenkins security:** currently disabled (`Unsecured` authorization strategy, `None` security realm) to simplify credential/API management during this internship implementation. This is **not** suitable for any shared or externally reachable Jenkins instance — re-enable authentication and use a real admin account with an API token before this pipeline is used outside a single-developer local environment.
