# Grafana and Prometheus Implementation Plan

> **Project:** CAP-19 Return & Refund Platform  
> **Environment:** WSL Ubuntu, Docker, Kind Kubernetes, Ansible  
> **Status:** Implementation started  
> **Date:** 2026-09-11

## 1. Objective

Add application and Kubernetes monitoring to the local Kind cluster managed from WSL. Prometheus will collect time-series metrics from the Spring Boot services, and Grafana will provide dashboards for service health, traffic, errors, latency, JVM usage, and pod availability.

Kubernetes Metrics Server will remain in place for HPA resource metrics. It is not a replacement for Prometheus because it does not provide the historical application metrics required by Grafana.

## 2. Target Architecture

```text
backend                 ┐
audit-service           │
notification-service   ├─ /actuator/prometheus ─> Prometheus ─> Grafana
feedback-service       ┘                              │             │
                                                     Kind        NodePort :30091
```

Prometheus will run in the `capsule` namespace and use Kubernetes service discovery to scrape the four Spring Boot services. Grafana will use Prometheus as its default data source.

## 3. Scope

### Included

- Micrometer Prometheus registry in all four Maven services.
- Prometheus metrics endpoint exposed through Actuator.
- Kubernetes Services and Deployments for Prometheus and Grafana.
- Prometheus scrape configuration for the four Java services.
- Grafana provisioning for the Prometheus data source.
- Persistent Grafana storage for dashboards and configuration.
- NodePorts for WSL access:
  - Prometheus: `30090`
  - Grafana: `30091`
- Ansible playbooks for monitoring deployment and smoke tests.
- Jenkins-ready validation commands.

### Excluded from the first implementation

- Production monitoring or a remote managed Grafana instance.
- Alertmanager and external email/Teams notifications.
- MongoDB exporter.
- Frontend browser performance metrics.
- Changes to business logic.

## 4. Implementation Phases

### Phase 1 - Application metrics

1. Add `micrometer-registry-prometheus` to `backend`, `audit-service`, `notification-service`, and `feedback-service`.
2. Configure Actuator exposure to include `prometheus`.
3. Keep liveness and readiness endpoints unchanged.
4. Build and test each Maven service.
5. Verify `/actuator/prometheus` returns Prometheus text format.

### Phase 2 - Kubernetes monitoring resources

Create `k8s/monitoring/` containing:

- `prometheus-configmap.yaml`
- `prometheus-deployment.yaml`
- `prometheus-service.yaml`
- `grafana-deployment.yaml`
- `grafana-service.yaml`
- `grafana-configmap.yaml`
- `grafana-pvc.yaml`

Prometheus will scrape the four service DNS names on their application ports. Grafana will connect to `http://prometheus:9090` inside the namespace.

### Phase 3 - Grafana dashboards

Create a provisioned dashboard with panels for:

- Requests per second by service.
- HTTP 4xx and 5xx rate.
- Response latency percentiles.
- JVM heap and non-heap memory.
- JVM CPU usage and thread count.
- Service availability and pod readiness.
- MongoDB health indicator from Actuator.

Dashboards must be stored as versioned JSON or provisioned ConfigMaps so they can be recreated from WSL without manual UI configuration.

### Phase 4 - Ansible automation

Add:

- `ansible/playbooks/monitoring.yml` to apply monitoring resources.
- `ansible/playbooks/monitoring-smoke-test.yml` to verify Prometheus and Grafana.
- Monitoring variables and NodePorts in `ansible/group_vars/all/vars.yml`.
- Monitoring imports in `ansible/playbooks/site.yml` after application deployment.

The Grafana admin password must be supplied through Ansible Vault or Jenkins credentials. It must not be committed to Git.

### Phase 5 - Jenkins integration

Add a guarded Jenkins stage after application deployment:

```text
Tests -> Docker builds -> Nexus push -> Ansible application deploy
     -> Ansible monitoring deploy -> rollout checks -> smoke tests
```

The stage should run only when `DEPLOY_TO_KIND=true` or after explicit manual approval. Jenkins must publish deployment and monitoring logs as build artifacts.

## 5. WSL Commands

Install the required WSL tools if needed:

```bash
sudo apt update
sudo apt install -y ansible curl
```

Install the Kubernetes Ansible collection:

```bash
export ANSIBLE_CONFIG=ansible/ansible.cfg
ansible-galaxy collection install -r ansible/requirements.yml
```

Validate application metrics after implementation:

```bash
curl http://localhost:30081/actuator/prometheus
curl http://localhost:30082/actuator/prometheus
curl http://localhost:30083/actuator/prometheus
curl http://localhost:30084/actuator/prometheus
```

Deploy monitoring to Kind:

```bash
ansible-playbook ansible/playbooks/monitoring.yml
ansible-playbook ansible/playbooks/monitoring-smoke-test.yml
```

Open the tools from WSL/Windows:

- Prometheus: `http://localhost:30090`
- Grafana: `http://localhost:30091`

## 6. Security and Reliability

- Use a Kubernetes Secret or Ansible Vault for the Grafana administrator password.
- Keep Grafana and Prometheus NodePorts limited to the local development environment.
- Do not expose the Prometheus endpoint through the public frontend proxy.
- Use persistent storage for Grafana only; Prometheus persistence can be added later for longer retention.
- Set resource requests and limits for both monitoring components.
- Add readiness and liveness probes for Prometheus and Grafana.
- Keep monitoring deployment separate from application image deployment so a dashboard failure cannot modify business services.

## 7. Acceptance Criteria

- All four Spring Boot services expose `/actuator/prometheus` successfully.
- Prometheus is Running and reports four healthy scrape targets.
- Grafana is Running and can query Prometheus.
- Grafana is reachable at `http://localhost:30091`.
- A dashboard displays request, error, latency, JVM, and availability metrics.
- Ansible monitoring deployment is repeatable and passes syntax checks.
- Monitoring smoke tests fail when Prometheus or Grafana is unavailable.
- No credentials are committed or printed in logs.

## 8. Current Implementation Status

| Item | Status |
|---|---|
| Plan document | Complete |
| Micrometer dependencies | Complete |
| Actuator Prometheus exposure | Complete |
| Prometheus Kubernetes resources | Complete |
| Grafana Kubernetes resources | Complete |
| Grafana dashboard provisioning | Complete |
| Ansible monitoring playbooks | Complete |
| Jenkins monitoring stage | Pending |
| Live WSL/Kind validation | Pending |
