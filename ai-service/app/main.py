import hmac
import os

from fastapi import Depends, FastAPI, Header, HTTPException


app = FastAPI(
    title="FabriTrack AI Service",
    version="0.2.0",
    description="Private decision-support service for FabriTrack. No ERP data is stored here.",
)


def verify_service_token(x_service_token: str | None = Header(default=None)) -> None:
    expected = os.getenv("FABRITRACK_AI_SERVICE_TOKEN", "")
    if not expected or not x_service_token or not hmac.compare_digest(x_service_token, expected):
        raise HTTPException(status_code=401, detail="Service authentication failed")


@app.get("/internal/health", tags=["operations"], dependencies=[Depends(verify_service_token)])
def health() -> dict[str, str]:
    """Authenticated liveness endpoint; exposes no secrets or runtime configuration."""
    return {"status": "ok", "service": "fabritrack-ai"}
