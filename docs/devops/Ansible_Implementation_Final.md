# Ansible Implementation Final Report

> **Project:** CAP-19 Return & Refund Platform  
> **Environment:** WSL Ubuntu, Docker, Nexus, Kind Kubernetes, Jenkins  
> **Status:** Implemented and syntax-validated  
> **Date:** 2026-09-11

## 1. Summary

Ansible has been implemented as the environment and deployment automation layer for the Capsule Return & Refund Platform. It runs from WSL Ubuntu against the local Kind Kubernetes cluster. Jenkins remains responsible for testing, Docker image creation, and publishing images to Nexus. Ansible consumes the validated Git commit SHA and deploys the corresponding immutable images to Kubernetes.

The implementation supports preflight validation, Kind checks, registry-secret management, Kubernetes deployment, rollout verification, application smoke tests, and explicit rollback.

## 2. Implemented Files

```text
ansible/
├── ansible.cfg
├── inventory/hosts.ini
├── group_vars/all/vars.yml
├── requirements.yml
├── README.md
└── playbooks/
    ├── preflight.yml
    ├── kind.yml
    ├── registry.yml
    ├── deploy.yml
    ├── smoke-test.yml
    ├── rollback.yml
    └── site.yml
```

The repository `.gitignore` also excludes Ansible Vault password files, retry files, generated output, and local kubeconfig data.

## 3. Responsibilities

| Component | Responsibility |
|---|---|
| GitHub Actions | Pull-request and main-branch test validation |
| Jenkins | Checkout, Java tests, MongoDB integration tests, frontend checks, Docker builds, Nexus image pushes |
| Ansible | WSL/Kind preflight, Kubernetes deployment, rollout checks, smoke tests, and rollback |
| Nexus | Stores immutable Docker images |
| Kind Kubernetes | Runs the application services locally |

This creates a clear delivery flow:

```text
Code change
  -> Jenkins tests and builds
  -> Docker images tagged with Git SHA
  -> Nexus push
  -> Ansible deployment to Kind
  -> Rollout verification
  -> Smoke tests
```

## 4. Implemented Automation

### Preflight

`preflight.yml` verifies:

- Required WSL commands are available.
- Docker is running.
- The active Kubernetes context is `kind-capsule-cluster`.
- The expected Kind cluster exists.
- The `capsule` namespace exists.
- Nexus is reachable.
- `capsule-secret` and `nexus-registry-credentials` exist in Kubernetes.

### Kind and registry preparation

- `kind.yml` verifies the Kind cluster and can create it when `kind_create=true`.
- It can create the `capsule` namespace when `create_namespace=true`.
- `registry.yml` creates or updates the Nexus pull secret using protected variables.
- Registry credentials are hidden with `no_log: true`.

### Deployment

`deploy.yml`:

- Requires an immutable hexadecimal Git SHA.
- Applies ConfigMaps, Services, Deployments, and HPA resources.
- Does not apply the committed plaintext Kubernetes secret.
- Updates all five application images:
  - backend
  - audit-service
  - notification-service
  - feedback-service
  - frontend
- Adds the deployed commit SHA as a Kubernetes change-cause annotation.
- Waits for every application rollout to complete.

### Verification and rollback

- `smoke-test.yml` checks Kubernetes rollouts, pod readiness, frontend access, service health endpoints, and frontend API proxy access.
- `rollback.yml` requires `rollback_all=true` before reverting deployments and then waits for rollback completion.
- `site.yml` provides a combined preflight, deploy, and smoke-test workflow.

## 5. WSL Usage

Run from the repository root in WSL Ubuntu:

```bash
export ANSIBLE_CONFIG=ansible/ansible.cfg
```

Validate the environment:

```bash
ansible-playbook ansible/playbooks/preflight.yml
```

Deploy an image already pushed to Nexus:

```bash
ansible-playbook ansible/playbooks/deploy.yml \
  -e image_tag=<git-sha> \
  -e registry_host=172.20.0.3:8092
```

Run smoke tests:

```bash
ansible-playbook ansible/playbooks/smoke-test.yml
```

Roll back all application deployments:

```bash
ansible-playbook ansible/playbooks/rollback.yml -e rollback_all=true
```

Prepare the Kind cluster when required:

```bash
ansible-playbook ansible/playbooks/kind.yml \
  -e kind_create=true \
  -e create_namespace=true
```

Create or refresh the Nexus pull secret through protected variables:

```bash
ansible-playbook ansible/playbooks/registry.yml \
  -e nexus_username="$NEXUS_USER" \
  -e nexus_password="$NEXUS_PASS"
```

## 6. Security Controls

- No passwords or tokens are stored in Ansible playbooks.
- Registry credentials must come from Jenkins credentials, environment variables, or Ansible Vault.
- Secret-handling tasks use `no_log: true`.
- The committed `k8s/secrets/capsule-secret.yaml` is intentionally not applied by Ansible.
- Immutable Git SHA image tags are required; deployment does not use `latest`.
- Rollback requires an explicit operator flag.
- Jenkins authentication must be enabled before exposing Jenkins outside the local WSL environment.

## 7. Validation Evidence

Completed validations:

- Every Ansible playbook passed `ansible-playbook --syntax-check` in WSL.
- `ansible-inventory --graph` resolved the localhost inventory.
- `ansible local -m ping` returned `pong`.
- `git diff --check` passed for the implementation changes.

`ansible-lint` was not run because it is not currently installed in the WSL environment.

A live deployment, smoke test, and rollback were not executed during implementation because they require the active Kind cluster, Nexus registry, and Kubernetes secrets.

## 8. Completion Status

| Area | Status |
|---|---|
| Ansible project structure | Complete |
| WSL localhost inventory | Complete |
| Preflight validation | Complete |
| Kind preparation | Complete |
| Nexus pull-secret automation | Complete |
| Immutable Kubernetes deployment | Complete |
| Rollout verification | Complete |
| Smoke tests | Complete |
| Explicit rollback | Complete |
| Jenkins integration stage | Pending |
| Live Kind deployment evidence | Pending environment execution |
| Ansible lint validation | Pending installation of `ansible-lint` |

The next delivery step is to add a guarded Jenkins stage that invokes `deploy.yml` only after successful image publishing and, initially, only when `DEPLOY_TO_KIND=true` or a manual approval is granted.
