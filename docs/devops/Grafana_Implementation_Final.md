# Grafana Implementation Final Report

> **Project:** CAP-19 Return & Refund Platform  
> **Environment:** WSL Ubuntu, Docker, Kind Kubernetes, Ansible  
> **Status:** Implemented and runtime-validated  
> **Date:** 2026-09-11

## 1. Summary

Prometheus and Grafana have been implemented for the local Kind Kubernetes environment managed from WSL. Prometheus collects metrics from the four Spring Boot services, and Grafana provides a provisioned service overview dashboard.

The implementation includes application metrics, Kubernetes monitoring resources, Grafana datasource and dashboard provisioning, persistent storage, health probes, Ansible deployment automation, smoke tests, and local WSL access through port forwarding.

## 2. Monitoring Architecture

```text
Backend services
  backend, audit-service, notification-service, feedback-service
                         |
                         | /actuator/prometheus
                         v
                    Prometheus
                    NodePort 30090
                         |
                         v
                      Grafana
                    NodePort 30091
```

Kubernetes Metrics Server remains separate and continues to support HPA CPU metrics. Prometheus provides historical application metrics for Grafana.

## 3. Implemented Changes

### Application metrics

Added `micrometer-registry-prometheus` to:

- `backend/pom.xml`
- `audit-service/pom.xml`
- `notification-service/pom.xml`
- `feedback-service/pom.xml`

The four services now expose:

```text
/actuator/prometheus
```

The existing health, liveness, readiness, and generic metrics endpoints remain enabled.

### Kubernetes resources

Added the `k8s/monitoring/` resources:

```text
k8s/monitoring/
├── prometheus-configmap.yaml
├── prometheus-deployment.yaml
├── prometheus-service.yaml
├── prometheus-pvc.yaml
├── grafana-configmap.yaml
├── grafana-dashboard-configmap.yaml
├── grafana-deployment.yaml
├── grafana-service.yaml
└── grafana-pvc.yaml
```

Prometheus scrapes these service targets:

```text
backend:8080/actuator/prometheus
 audit-service:8082/actuator/prometheus
 notification-service:8081/actuator/prometheus
 feedback-service:8084/actuator/prometheus
```

Grafana is provisioned with Prometheus at:

```text
http://prometheus:9090
```

### Dashboard

The provisioned `Capsule Service Overview` dashboard includes:

- HTTP requests per second
- HTTP 5xx rate
- JVM memory usage
- Service availability

Dashboard data is stored in `grafana-dashboard-configmap.yaml`, so it can be recreated without manual Grafana UI configuration.

### Ansible automation

Added:

- `ansible/playbooks/monitoring.yml`
- `ansible/playbooks/monitoring-smoke-test.yml`

Updated:

- `ansible/playbooks/site.yml`
- `ansible/group_vars/all/vars.yml`
- `ansible/README.md`

The Grafana administrator password is injected through a Kubernetes Secret and is not stored in Git.

## 4. WSL Access

Monitoring is available from WSL using port forwarding:

```bash
export KUBECONFIG=/tmp/capsule-kubeconfig

kubectl port-forward --address 0.0.0.0 \
  -n capsule svc/prometheus 30090:9090

kubectl port-forward --address 0.0.0.0 \
  -n capsule svc/grafana 30091:3000
```

Open these URLs:

```text
Prometheus: http://localhost:30090
Grafana:    http://localhost:30091
Dashboard:  http://localhost:30091/d/capsule-overview/capsule-service-overview
```

Grafana login uses the `admin` user and the password supplied when the `grafana-secret` Kubernetes Secret was created.

## 5. Runtime Validation Evidence

Verified in the WSL Kind environment:

- Prometheus pod reached `Ready`.
- Grafana pod reached `Ready`.
- Grafana datasource provisioning completed successfully.
- Grafana dashboard provisioning completed successfully.
- Prometheus readiness returned HTTP `200`.
- Grafana health returned HTTP `200`.
- Backend target reported `up`.
- Audit-service target reported `up`.
- Notification-service target reported `up`.
- Feedback-service target reported `up` after the updated image rollout.
- All four Java application pods reached `Ready`.

The final Prometheus target state was:

```text
backend              up
audit-service        up
notification-service up
feedback-service     up
```

## 6. Important Environment Fixes

### Kind port forwarding

The existing Kind cluster was created before monitoring ports were added. The persistent configuration now includes:

- Prometheus host port `30090`
- Grafana host port `30091`

Until the cluster is recreated with the updated Kind configuration, `kubectl port-forward` is required.

### Nexus registry address

After the Kind restart, the Nexus container IP changed. Kubernetes image references, the Ansible registry default, the Kubernetes pull secret, and the Kind containerd HTTP registry configuration must use the current Nexus address. The local validation used:

```text
172.20.0.2:8092
```

This is environment-specific and should be discovered or injected rather than treated as a permanent production address.

### Metrics-enabled images

The first running images predated the Micrometer changes and returned `404` or `500` for `/actuator/prometheus`. The four Java images were rebuilt and loaded into Kind with the tag:

```text
metrics-20260911
```

The live Kind Deployments were then switched to those local images with `imagePullPolicy: IfNotPresent`.

## 7. Security Controls

- Grafana credentials are stored in a Kubernetes Secret.
- The Grafana password is not committed to the repository.
- Prometheus and Grafana are intended for the local WSL/Kind environment.
- Prometheus is not exposed through the public frontend proxy.
- Grafana uses persistent storage through `grafana-data`.
- Prometheus uses persistent storage through `prometheus-data`.
- The Grafana Deployment uses the `Recreate` strategy to avoid concurrent writes to its SQLite database.

## 8. Validation Commands

Run from the repository root in WSL:

```bash
export ANSIBLE_CONFIG=ansible/ansible.cfg

ansible-playbook ansible/playbooks/monitoring.yml \
  -e grafana_admin_password=<protected-password> \
  --syntax-check

ansible-playbook ansible/playbooks/monitoring-smoke-test.yml \
  --syntax-check

kubectl apply --dry-run=client -f k8s/monitoring/

kubectl get pods -n capsule
kubectl get svc prometheus grafana -n capsule
```

## 9. Completion Status

| Area | Status |
|---|---|
| Prometheus Micrometer dependencies | Complete |
| Actuator Prometheus endpoint | Complete |
| Prometheus Kubernetes deployment | Complete |
| Grafana Kubernetes deployment | Complete |
| Persistent monitoring storage | Complete |
| Grafana datasource provisioning | Complete |
| Grafana dashboard provisioning | Complete |
| Ansible monitoring deployment | Complete |
| Monitoring smoke-test playbook | Complete |
| WSL/Kind runtime validation | Complete |
| Jenkins monitoring stage | Pending |
| Automatic Nexus IP discovery | Recommended follow-up |
| Alertmanager notifications | Out of scope for first implementation |

## 10. Next Recommended Improvement

Add a guarded Jenkins stage that builds and publishes the metrics-enabled images, invokes `ansible/playbooks/monitoring.yml`, and runs `monitoring-smoke-test.yml` after deployment. This will make monitoring part of the project’s continuous delivery flow instead of a manual WSL operation.
