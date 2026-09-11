# Ansible Operations

These playbooks run from WSL Ubuntu against the local Kind cluster. Jenkins owns tests, Docker builds, and Nexus publishing; Ansible owns environment checks, Kubernetes deployment, smoke tests, and rollback.

## Install

```bash
sudo apt update
sudo apt install -y ansible python3-pip
ansible-galaxy collection install -r ansible/requirements.yml
```

Run commands from the repository root. `ANSIBLE_CONFIG` is explicit because the configuration file is stored under `ansible/`:

```bash
export ANSIBLE_CONFIG=ansible/ansible.cfg
ansible-playbook ansible/playbooks/preflight.yml
ansible-playbook ansible/playbooks/deploy.yml -e image_tag=<git-sha> -e registry_host=172.20.0.3:8092
ansible-playbook ansible/playbooks/monitoring.yml -e grafana_admin_password=<protected-password>
ansible-playbook ansible/playbooks/smoke-test.yml
ansible-playbook ansible/playbooks/monitoring-smoke-test.yml
ansible-playbook ansible/playbooks/rollback.yml -e rollback_all=true
```

The deployment requires an existing Kubernetes secret named `nexus-registry-credentials` and an application secret named `capsule-secret`. Do not apply `k8s/secrets/capsule-secret.yaml`; provide secret values through Jenkins credentials or Ansible Vault.
