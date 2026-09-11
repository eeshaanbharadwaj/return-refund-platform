# Ansible Implementation Plan

> **Project:** CAP-19 Return & Refund Platform  
> **Environment:** WSL Ubuntu, Docker, Nexus, Kind Kubernetes, Jenkins  
> **Status:** Planning only  
> **Owner:** Project team

## 1. Purpose

Introduce Ansible as the repeatable operations and deployment automation layer for the WSL environment. Ansible will prepare the local toolchain, configure Docker and the Kind cluster, manage Kubernetes deployment inputs, run health checks, and provide a controlled rollback path.

Jenkins remains responsible for source checkout, tests, Docker image builds, and image publishing to Nexus. Ansible will be called by Jenkins only after those stages succeed. This separation keeps build logic in Jenkins and environment/deployment logic in Ansible.

## 2. Current State and Target State

### Current state

- GitHub Actions validates pull requests and pushes to `main`.
- Jenkins runs backend unit tests, backend MongoDB integration tests, frontend validation, Docker image builds, and Nexus image pushes.
- Docker Compose supports local multi-service execution.
- Kind Kubernetes manifests exist under `k8s/`.
- Kubernetes deployment, rollout checks, smoke checks, and rollback are currently manual shell commands.
- Jenkins executes on or against the WSL environment and uses a local Kind cluster.

### Target state

```text
GitHub / Jenkins
        |
        | tests, build, scan, push immutable images
        v
Nexus registry
        |
        | Jenkins invokes Ansible with approved image tag
        v
Ansible controller in WSL
        |
        +-- localhost: Docker, Kind, kubectl, Nexus connectivity
        +-- Kubernetes: namespace, secrets, manifests, rollout
        +-- smoke tests and rollback
```

The first implementation targets one WSL host and one local Kind cluster. Remote Linux hosts can be added later without changing the application deployment contract.

## 3. Scope

### In scope

- Ansible installation and version verification in WSL Ubuntu.
- Repository-local Ansible project structure.
- Idempotent setup checks for Java, Maven, Node.js, npm, Docker, Kind, `kubectl`, and Git.
- Docker daemon and Nexus connectivity checks.
- Kind cluster and `capsule` namespace readiness checks.
- Kubernetes deployment using immutable image tags supplied at runtime.
- Registry pull-secret creation from protected variables.
- Rollout status, pod readiness, service health, and application smoke tests.
- Controlled rollback using Kubernetes rollout history.
- Jenkins invocation and documented dry-run/manual execution.
- Ansible linting, check mode, and failure handling.

### Out of scope for the first phase

- Replacing Jenkins test and image-build stages.
- Creating a production cluster or cloud infrastructure.
- Storing passwords, tokens, or MongoDB credentials in the repository.
- Managing application business logic or database migrations.
- Replacing Kubernetes Deployments with a new Helm chart.
- Automatic production deployment without an approval policy.

## 4. Proposed Repository Layout

```text
ansible/
├── ansible.cfg
├── inventory/
│   ├── hosts.ini
│   └── group_vars/
│       └── all.yml
├── group_vars/
│   └── all/
│       ├── vars.yml
│       └── vault.yml              # encrypted with ansible-vault
├── playbooks/
│   ├── site.yml                   # complete controlled run
│   ├── preflight.yml              # WSL, Docker, Kind, kubectl checks
│   ├── kind.yml                   # cluster and namespace prerequisites
│   ├── registry.yml               # Nexus connectivity and pull secret
│   ├── deploy.yml                 # application deployment
│   ├── smoke-test.yml             # endpoint and Kubernetes checks
│   └── rollback.yml               # explicit rollback operation
├── roles/
│   ├── wsl-preflight/
│   ├── kind-cluster/
│   ├── nexus-registry/
│   ├── capsule-deploy/
│   ├── smoke-tests/
│   └── rollback/
└── templates/
    └── image-overrides.yaml.j2
```

The exact role split may be reduced for the first implementation if the playbooks remain readable and idempotent. Ansible modules should be preferred over shell commands; shell commands are reserved for checks where no suitable module exists, such as `kind get clusters`.

## 5. Design Decisions

| Decision | Planned approach | Reason |
|---|---|---|
| Controller | WSL Ubuntu localhost | Matches the current development and Kind environment |
| Inventory | `localhost ansible_connection=local` initially | No SSH-managed hosts are required for local Kind |
| Kubernetes access | `kubernetes.core` modules where practical, `kubectl` only where required | Gives idempotent resources while retaining compatibility with existing YAML |
| Image version | Required `image_tag` variable, normally the Git SHA | Prevents accidental deployment of `latest` |
| Registry address | Separate WSL and Kind-node values | WSL uses `localhost:8092`; Kind pulls through the Nexus address configured for the cluster network |
| Secrets | Jenkins credentials for CI; Ansible Vault for local protected values | Prevents secret values from entering Git or console output |
| Deployment model | Apply existing `k8s/` manifests with controlled image overrides | Minimizes application changes and preserves the current Kubernetes design |
| Production safety | Manual approval before any non-local environment | The first target is local Kind, not production |

## 6. Implementation Phases

### Phase 0 - Confirm prerequisites

**Tasks**

- Confirm WSL distribution and Ubuntu version.
- Confirm Ansible, Python 3, Docker, Kind, `kubectl`, and Jenkins access.
- Confirm the active Kubernetes context is `kind-capsule-cluster`.
- Confirm the `capsule` namespace and Nexus registry are reachable.
- Decide whether the Ansible collection `kubernetes.core` can be installed from the approved package source.

**Validation**

```bash
ansible --version
python3 --version
docker version
kind version
kubectl config current-context
kubectl get namespace capsule
curl -fsS http://localhost:8091/service/rest/v1/status
```

**Acceptance criteria**

- Every required command succeeds in the WSL shell used by Jenkins.
- The active context is the intended local Kind cluster.
- No credentials are printed in the evidence or committed to Git.

### Phase 1 - Add Ansible project scaffolding

**Tasks**

- Add `ansible/ansible.cfg` with the repository inventory, YAML output, and host-key behavior appropriate for localhost.
- Add a localhost inventory and non-secret defaults.
- Add `requirements.yml` for pinned Ansible collections, including `kubernetes.core` if selected.
- Add `.gitignore` rules for Vault passwords, generated kubeconfig files, retry files, and temporary rendered manifests.
- Add a short Ansible README with setup and execution commands.

**Acceptance criteria**

- `ansible-inventory --graph` resolves the localhost inventory.
- `ansible all -m ping` succeeds without SSH.
- `ansible-lint` reports no blocking errors for committed playbooks.

### Phase 2 - Implement WSL and platform preflight

**Tasks**

- Check required binaries and minimum versions.
- Check Docker daemon availability and current user permissions.
- Check Kind cluster existence and active `kubectl` context.
- Check that the `capsule` namespace exists; create it only when explicitly enabled.
- Check Nexus registry reachability from WSL and from the Kind node.
- Check required Kubernetes pull secret without exposing its value.

**Important behavior**

- The default mode must fail with a clear message when a prerequisite is missing.
- Installation tasks should be opt-in, for example `--tags install`, because modifying the WSL host during a deployment run is risky.
- Preflight should be safe to run repeatedly.

### Phase 3 - Automate Kind and registry prerequisites

**Tasks**

- Verify or create the Kind cluster from `k8s/kind-config.yaml` only when `kind_create=true`.
- Verify the Nexus container is attached to the Kind Docker network.
- Verify the Kind containerd registry configuration is present for the configured Nexus address.
- Create or refresh the Kubernetes registry pull secret from Vault/Jenkins-injected variables.
- Wait for the `capsule` namespace and required platform resources to become available.

**Acceptance criteria**

- A fresh or recreated local Kind cluster can be prepared by one documented playbook run.
- A second run produces no unnecessary changes.
- Registry credentials do not appear in Ansible output.

### Phase 4 - Automate application deployment

**Tasks**

- Require an immutable `image_tag` such as the Jenkins Git SHA.
- Render or patch image references for `backend`, `audit-service`, `notification-service`, `feedback-service`, and `frontend`.
- Apply the namespace prerequisites, ConfigMap, secret references, Deployments, Services, and HPA in a controlled order.
- Use `kubectl`/Ansible wait behavior for rollout completion.
- Record the deployed commit SHA as a Kubernetes change cause or deployment annotation.
- Avoid applying plaintext secret manifests from source control.

**Example execution contract**

```bash
ansible-playbook ansible/playbooks/deploy.yml \
  -e image_tag=471d33a150df \
  -e registry_host=172.20.0.3:8092 \
  -e environment_name=kind
```

**Acceptance criteria**

- All five application Deployments reference the requested immutable tag.
- All required pods reach Ready state.
- A failed rollout returns a non-zero Ansible exit code.
- No `latest` tag is introduced by the deployment playbook.

### Phase 5 - Add smoke tests and rollback

**Smoke tests**

- Check frontend NodePort response.
- Check backend, notification, audit, and feedback Actuator health endpoints.
- Check frontend-to-backend and frontend-to-audit proxy paths.
- Check pod readiness, restart counts, and rollout status.
- Capture failing pod names and recent logs without printing secrets.

**Rollback**

- Require an explicit deployment name or `rollback_all=true`.
- Run `kubectl rollout undo` only when the operator passes the rollback flag.
- Wait for the previous revision to become Ready.
- Re-run smoke tests after rollback.

**Acceptance criteria**

- Smoke-test failure fails the playbook.
- Rollback is explicit, observable, and verifiable.
- A failed smoke test does not silently report deployment success.

### Phase 6 - Integrate with Jenkins

**Tasks**

- Add an optional Jenkins stage after image push: `Ansible Deploy to Kind`.
- Pass the validated Git SHA from `GIT_SHORT_SHA` as `image_tag`.
- Inject registry and Kubernetes credentials through Jenkins bindings, not command-line literals.
- Run `ansible-playbook --check` before the real deployment where supported.
- Require a manual approval input before deployment if the job targets anything beyond local Kind.
- Publish Ansible output and deployment metadata as Jenkins artifacts.

**Recommended Jenkins flow**

```text
Tests -> Docker build -> image scan -> Nexus push
     -> Ansible preflight/check mode -> approval
     -> Ansible deploy -> rollout wait -> smoke tests
     -> failure notification / explicit rollback
```

The first Jenkins integration should be disabled by default or restricted to a parameter such as `DEPLOY_TO_KIND=true` until the playbooks have passed manual validation.

## 7. Security Requirements

- Do not commit Nexus passwords, GitHub tokens, kubeconfig files, or MongoDB credentials.
- Use `ansible-vault` for local encrypted variables and Jenkins credentials for pipeline execution.
- Set `no_log: true` on tasks that handle passwords or tokens.
- Use least-privilege Kubernetes credentials where possible.
- Keep local Nexus HTTP registry access limited to the WSL/Kind development environment.
- Re-enable Jenkins authentication before exposing Jenkins beyond localhost.
- Do not use the repository’s plaintext Kubernetes Secret as the source for new automation.
- Review rendered manifests before applying them to any shared environment.

## 8. Testing and Quality Gates

Run these checks for every Ansible change:

```bash
ansible-playbook ansible/playbooks/preflight.yml --syntax-check
ansible-playbook ansible/playbooks/deploy.yml --syntax-check
ansible-lint ansible/playbooks ansible/roles
ansible-playbook ansible/playbooks/preflight.yml --check
ansible-playbook ansible/playbooks/deploy.yml \
  -e image_tag=<validated-sha> \
  --check --diff
```

Run the following only against the local Kind environment after review:

```bash
ansible-playbook ansible/playbooks/deploy.yml -e image_tag=<validated-sha>
ansible-playbook ansible/playbooks/smoke-test.yml
ansible-playbook ansible/playbooks/rollback.yml -e rollback_all=true
ansible-playbook ansible/playbooks/smoke-test.yml
```

The application gates remain mandatory: Java unit tests, backend MongoDB integration tests, frontend tests, lint, build, Docker image build, and Nexus push must succeed before Ansible deployment is allowed.

## 9. Deliverables

1. `ansible/` project structure and pinned collection requirements.
2. Localhost WSL inventory and documented variables.
3. Preflight and Kind/registry prerequisite playbooks.
4. Kubernetes deployment playbook using immutable image tags.
5. Smoke-test and explicit rollback playbooks.
6. Vault/Jenkins credential integration with no secret leakage.
7. Jenkins integration stage guarded by an explicit deployment parameter or approval.
8. Ansible README and updates to the Jenkins operations runbook.
9. Validation evidence for syntax check, lint, check mode, deployment, smoke test, and rollback.

## 10. Definition of Done

- A new WSL setup can be checked and prepared using documented Ansible commands.
- Re-running setup and deployment is idempotent.
- A Jenkins-produced Git SHA can be deployed without editing Kubernetes YAML by hand.
- Kubernetes rollout and application smoke checks are automated and fail the run when unhealthy.
- Rollback is available as a deliberate operator action and is followed by verification.
- Secrets are injected securely and are absent from Git, rendered artifacts, and logs.
- The documentation clearly states that Jenkins owns CI/image publishing and Ansible owns environment/deployment automation.
