# ShareLab — VirtualBox Ubuntu Server VM & Kubernetes Setup Guide

This guide walks through setting up the **VirtualBox Ubuntu Server 24.04 LTS** virtual machine, installing **Docker**, **`kubectl`**, and a local **K3d** Kubernetes cluster, deploying **ShareLab** from the `k8s/` manifests, and verifying persistent storage and browser access.

---

## 1. VirtualBox VM Setup & Sizing

### Recommended Specifications
| Resource | Recommended | Minimum |
| --- | --- | --- |
| **OS** | Ubuntu Server 24.04 LTS (64-bit) | Ubuntu Server 22.04 LTS |
| **vCPUs** | 2–4 cores | 2 cores |
| **RAM** | 4–6 GB | 4 GB |
| **Disk** | 30 GB (Dynamic VDI) | 25 GB |
| **Graphics** | Default (VMSVGA) | Default |

> **Tip:** During Ubuntu Server installation, enable **OpenSSH Server** so you can connect from your host terminal (`ssh`) and copy/paste commands comfortably.

### Networking Options
Choose **one** of the following in **VM Settings → Network → Adapter 1**:

1. **NAT with Port Forwarding (works on any Wi-Fi/corporate network)**
   Add these port-forwarding rules under **Advanced → Port Forwarding**:
   | Name | Protocol | Host IP | Host Port | Guest Port | Purpose |
   | --- | --- | --- | --- | --- | --- |
   | `ssh` | TCP | `127.0.0.1` | `2222` | `22` | SSH into the VM |
   | `compose` | TCP | `127.0.0.1` | `8080` | `8080` | Docker Compose app |
   | `k8s-nodeport` | TCP | `127.0.0.1` | `30080` | `30080` | Kubernetes frontend NodePort |

   Connect via SSH from the host:
   ```bash
   ssh -p 2222 <ubuntu-user>@127.0.0.1
   ```
   Access ShareLab in your host browser at: `http://localhost:30080`

2. **Bridged Adapter (direct LAN IP on the VM)**
   - The VM receives its own IP address from your router (find it with `ip a` inside the VM).
   - Connect via `ssh <ubuntu-user>@<VM_IP>`.
   - Access ShareLab at `http://<VM_IP>:30080`.
   - Update `CORS_ALLOWED_ORIGINS` in `k8s/configmap.yaml` only if accessing the API directly from a different origin (same-origin requests through Nginx `/api/` work regardless of IP/hostname).

---

## 2. Ubuntu Base Setup & Docker Engine

Update the system and install prerequisite tools:

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y ca-certificates curl gnupg git
```

Install Docker Engine and the Docker Compose plugin from Docker's official repository:

```bash
sudo install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg \
  | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg
sudo chmod a+r /etc/apt/keyrings/docker.gpg

echo \
  "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] \
  https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
```

Allow your user to run Docker without `sudo`:

```bash
sudo usermod -aG docker "$USER"
newgrp docker
```

Verify Docker and Compose:

```bash
docker --version
docker compose version
docker run --rm hello-world
```

---

## 3. Installing `kubectl` & Local Kubernetes (K3d)

### Why K3d instead of Minikube?
**K3d** runs lightweight **K3s** Kubernetes nodes directly inside Docker containers. On a VirtualBox VM with 4–6 GB RAM it starts in seconds, uses far less memory/CPU than Minikube, integrates directly with the local Docker daemon (fast `k3d image import`), and forwards NodePorts cleanly to the VM host.

### Install `kubectl`
```bash
KUBECTL_VERSION=$(curl -fsSL https://dl.k8s.io/release/stable.txt)
curl -LO "https://dl.k8s.io/release/${KUBECTL_VERSION}/bin/linux/amd64/kubectl"
sudo install -o root -g root -m 0755 kubectl /usr/local/bin/kubectl
rm kubectl
kubectl version --client
```

### Install `k3d`
```bash
curl -s https://raw.githubusercontent.com/k3d-io/k3d/main/install.sh | bash
k3d version
```

### Create the Persistent Data Directory & Cluster
Create the host directory used by `postgres-pv` (`hostPath: /var/lib/sharelab/pgdata`) and launch the `sharelab` K3d cluster with NodePort `30080` exposed and the data directory mounted into the K3d server node:

```bash
sudo mkdir -p /var/lib/sharelab/pgdata
sudo chmod 700 /var/lib/sharelab/pgdata

k3d cluster create sharelab \
  --port "30080:30080@server:0" \
  --volume "/var/lib/sharelab/pgdata:/var/lib/sharelab/pgdata@server:0"
```

Verify the cluster is ready:

```bash
kubectl cluster-info
kubectl get nodes
```

> **Minikube Alternative:** If you prefer Minikube, start it with `minikube start --driver=docker --cpus=2 --memory=3072`, enable local image builds via `eval $(minikube docker-env)`, and expose NodePort `30080` using `kubectl port-forward -n sharelab svc/frontend 30080:8080` (or `minikube service frontend -n sharelab --url`). Note that with Minikube you may need to remove the explicit `hostPath` directory mapping or mount `/var/lib/sharelab/pgdata` into the Minikube container.

---

## 4. Deploying ShareLab to Kubernetes

Clone the repository inside the VM (if not already present):

```bash
git clone https://github.com/TUES-PBL-2026-2027/11V_24_Stefan_Konev.git
cd 11V_24_Stefan_Konev
```

### 4.1. Build & Import Local Docker Images
The manifests reference `ghcr.io/tues-pbl-2026-2027/sharelab-backend:latest` and `ghcr.io/tues-pbl-2026-2027/sharelab-frontend:latest` with `imagePullPolicy: IfNotPresent`. In Milestone 11 we build them locally and import them directly into K3d (no GHCR credentials needed yet). In Milestone 12, the CI/CD pipeline pushes immutable `:<git-sha>` tags to GHCR and updates these deployments automatically.

```bash
docker build -t ghcr.io/tues-pbl-2026-2027/sharelab-backend:latest ./backend
docker build -t ghcr.io/tues-pbl-2026-2027/sharelab-frontend:latest ./frontend

k3d image import \
  ghcr.io/tues-pbl-2026-2027/sharelab-backend:latest \
  ghcr.io/tues-pbl-2026-2027/sharelab-frontend:latest \
  -c sharelab
```

### 4.2. Create the Secret File (Never Commit Real Secrets)
`k8s/secret.yaml` is gitignored. Copy the example template and replace the placeholder values with strong secrets (`JWT_SECRET` must be at least 32 characters):

```bash
cp k8s/secret.example.yaml k8s/secret.yaml
nano k8s/secret.yaml
```

> **Tip:** Generate a strong random JWT secret with: `openssl rand -base64 36`

### 4.3. Apply Manifests in Dependency Order
```bash
# 1. Namespace, ConfigMap, and Secret
kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/secret.yaml

# 2. PostgreSQL storage, StatefulSet, and internal ClusterIP Service
kubectl apply -f k8s/postgres-pv-pvc.yaml
kubectl apply -f k8s/postgres-statefulset.yaml
kubectl apply -f k8s/postgres-service.yaml
kubectl rollout status statefulset/postgres -n sharelab --timeout=120s

# 3. Backend Deployment and internal ClusterIP Service
kubectl apply -f k8s/backend-deployment.yaml
kubectl apply -f k8s/backend-service.yaml
kubectl rollout status deployment/backend -n sharelab --timeout=180s

# 4. Frontend Deployment and NodePort Service (port 30080)
kubectl apply -f k8s/frontend-deployment.yaml
kubectl apply -f k8s/frontend-service.yaml
kubectl rollout status deployment/frontend -n sharelab --timeout=120s
```

---

## 5. Verification & Persistence Test (Defence Checklist)

### 5.1. Check All Resources
```bash
kubectl get all,pv,pvc,configmap,secret -n sharelab
```

Expected state:
- `persistentvolume/postgres-pv` is `Bound`
- `persistentvolumeclaim/postgres-pvc` is `Bound`
- `pod/postgres-0`, `pod/backend-*`, and `pod/frontend-*` are all `1/1 Running`
- `service/postgres` (`ClusterIP` on `5432`), `service/backend` (`ClusterIP` on `8080`), `service/frontend` (`NodePort` on `8080:30080/TCP`)

### 5.2. Verify Flyway Migrations & Seeder in Backend Logs
```bash
kubectl logs -n sharelab deployment/backend
```
Confirm Flyway applied:
- `V1__init_schema.sql` (5 tables, constraints, partial unique index for one `ORG_ADMIN` per org)
- `V2__seed_categories.sql` (6 predefined categories)
- `DevDataSeeder` output (when `SPRING_PROFILES_ACTIVE=dev` in `k8s/configmap.yaml`)

Also verify PostgreSQL is **not** exposed externally and tables exist:
```bash
kubectl exec -n sharelab statefulset/postgres -- \
  psql -U sharelab -d sharelab -c "\dt" -c "SELECT * FROM categories;"
```

### 5.3. Verify Browser & Reverse Proxy Access
Open in your host browser:
- NAT port forwarding: `http://localhost:30080`
- Bridged adapter: `http://<VM_IP>:30080`

Quick curl check from inside the VM:
```bash
curl -i http://localhost:30080/health
curl -i http://localhost:30080/api/categories   # Should return 401 (authentication required)
```

Log in with a seeded account, create a new equipment item or reservation request, and note it down for the persistence test below.

### 5.4. Verify PostgreSQL Persistence Across Pod Deletion
```bash
# Delete the PostgreSQL pod
kubectl delete pod postgres-0 -n sharelab

# Wait for the StatefulSet to recreate postgres-0 and become Ready
kubectl rollout status statefulset/postgres -n sharelab --timeout=120s

# Confirm the newly created record still exists in the database and UI
kubectl exec -n sharelab statefulset/postgres -- \
  psql -U sharelab -d sharelab -c "SELECT id, name, status FROM equipment ORDER BY id DESC LIMIT 5;"
```
Refresh the browser — your created record is still present because data is stored on `postgres-pv` (`/var/lib/sharelab/pgdata`) rather than inside the ephemeral container filesystem.

---

## 6. Troubleshooting & Teardown

### Common Issues
| Symptom | Likely Cause | Fix |
| --- | --- | --- |
| `ImagePullBackOff` / `ErrImagePull` | Local images not imported into K3d | Re-run `k3d image import ... -c sharelab` and confirm exact tag matches manifest |
| `postgres-pvc` stuck in `Pending` | `postgres-pv` not applied or wrong `storageClassName` | Check `kubectl describe pvc postgres-pvc -n sharelab`; ensure `k8s/postgres-pv-pvc.yaml` was applied |
| `backend` stuck in `CrashLoopBackOff` | Secret missing, wrong password, or short `JWT_SECRET` | Inspect `kubectl logs -n sharelab deployment/backend --previous` and `kubectl describe pod -n sharelab -l app=backend` |
| `frontend` `/api/*` returns `502 Bad Gateway` | Backend pod not Ready or Service DNS mismatch | Check `kubectl get pods -n sharelab` and `kubectl get endpoints backend -n sharelab` |
| Cannot open `localhost:30080` on host | Missing VirtualBox port-forward rule or K3d `--port` flag | Verify VM NAT rule `30080 -> 30080` and `k3d cluster list` |

### Useful Inspection Commands
```bash
kubectl describe pod -n sharelab -l app=backend
kubectl logs -n sharelab -f deployment/backend
kubectl logs -n sharelab -f deployment/frontend
kubectl logs -n sharelab -f statefulset/postgres
kubectl get events -n sharelab --sort-by=.lastTimestamp
```

### Teardown
Remove only the ShareLab Kubernetes resources (data in `/var/lib/sharelab/pgdata` is preserved because `reclaimPolicy: Retain`):
```bash
kubectl delete -f k8s/frontend-service.yaml -f k8s/frontend-deployment.yaml \
  -f k8s/backend-service.yaml -f k8s/backend-deployment.yaml \
  -f k8s/postgres-service.yaml -f k8s/postgres-statefulset.yaml \
  -f k8s/postgres-pv-pvc.yaml -f k8s/secret.yaml -f k8s/configmap.yaml
```

Delete the entire K3d cluster (and optionally wipe persisted data):
```bash
k3d cluster delete sharelab
# Optional: wipe persisted PostgreSQL files
# sudo rm -rf /var/lib/sharelab/pgdata
```
