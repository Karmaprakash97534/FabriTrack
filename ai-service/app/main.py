from fastapi import FastAPI

app = FastAPI(
    title="FabriTrack AI Service",
    version="0.1.0",
    description="Private decision-support service for FabriTrack. No ERP data is stored here.",
)


@app.get("/internal/health", tags=["operations"])
def health() -> dict[str, str]:
    """Liveness endpoint; deliberately exposes no secrets or runtime configuration."""
    return {"status": "ok", "service": "fabritrack-ai"}
