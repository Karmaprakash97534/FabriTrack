# Docker and Kubernetes

## What CI/CD currently does

- GitHub Actions runs the Java 17 backend tests/build.
- After backend verification, a Docker Buildx job builds the complete image (React/Vite frontend + Spring Boot backend) without publishing it.
- The existing Render development service continues to auto-deploy commits from `feature/manufacturing-erp-foundation`.
- Kubernetes manifests are templates only. No cluster credentials or cluster deployment are configured by this repository.

## Build locally

From the repository root:

```bash
docker build -t fabritrack:local .
docker run --rm -p 8080:8080 -e PORT=8080 fabritrack:local
```

The app requires runtime configuration for OAuth. For a real environment, supply the required values securely; never bake credentials into the image.

## Kubernetes preparation

1. Build and publish an immutable image tag to a registry you control.
2. Create the namespace and a Kubernetes Secret named `fabritrack-secrets` in that namespace. At minimum it must contain `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`. For a persistent production setup, also configure `SPRING_DATASOURCE_URL`, `DB_USERNAME`, and `DB_PASSWORD` for PostgreSQL. Use a registry pull secret if the image is private.
3. Replace the placeholder image in `k8s/deployment.yaml` with the published immutable tag.
4. Review resource limits, ingress/TLS, network policy, backup and monitoring requirements.
5. Apply only after the cluster, registry access, secrets and persistent database are ready:

```bash
kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/deployment.yaml
kubectl apply -f k8s/service.yaml
kubectl -n fabritrack rollout status deployment/fabritrack
kubectl -n fabritrack get pods,service
```

## Important data warning

The application falls back to an in-memory H2 database when `SPRING_DATASOURCE_URL` is absent. Kubernetes pods are replaceable; do not use this fallback for real customer data. Configure managed/persistent PostgreSQL and backups before production use. The deployment template deliberately uses one replica until shared persistent storage is configured.

## Render vs Kubernetes

Render is the current hosted development environment and already has automatic deployment from the development branch. Kubernetes is a separate hosting target; applying these manifests does not change or deploy to Render or production.
