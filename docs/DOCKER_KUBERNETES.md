# Docker, GHCR and Kubernetes CI/CD

## Automated pipeline

On pushes to `feature/manufacturing-erp-foundation`, GitHub Actions:

1. Runs Java 17 Maven verification.
2. Builds the React/Vite frontend.
3. Builds the multi-stage Docker image.
4. Publishes immutable `ghcr.io/karmaprakash97534/fabritrack:<commit-sha>` and convenience `:dev` tags to GitHub Container Registry.

Pull requests to `main` run verification but do not publish images or deploy.

## Optional Kubernetes continuous deployment

Kubernetes deployment is deliberately opt-in. To enable it, configure these GitHub repository settings only after a cluster has been provisioned:

- Repository variable `KUBERNETES_DEPLOY_ENABLED=true`
- Repository secret `KUBE_CONFIG` containing the cluster kubeconfig.

Before enabling, create the namespace secret `fabritrack-secrets` with required OAuth values and persistent PostgreSQL settings, and configure an image pull secret for GHCR if the package is private. The cluster identity must have permission to update the FabriTrack Deployment and Service.

The workflow applies the manifests, sets the Deployment image to the exact commit SHA tag, and waits for rollout. Do not enable this until ingress/TLS, backups, monitoring, PostgreSQL and secret management have been reviewed.

## Local Docker build

```bash
docker build -t fabritrack:local .
docker run --rm -p 8080:8080 -e PORT=8080 fabritrack:local
```

## Data safety

The app falls back to in-memory H2 when `SPRING_DATASOURCE_URL` is absent. Kubernetes pods are replaceable; do not use H2 for real customer data. Configure persistent PostgreSQL and backups first. The Deployment stays at one replica until shared persistent storage is ready.

## Hosting separation

Render remains the current development host and auto-deploys the development branch. GHCR image publishing is a separate artifact workflow. Kubernetes deployment is disabled until explicitly configured. Neither workflow deploys to the production Render service or changes `main`.
