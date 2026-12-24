from fastapi.testclient import TestClient

from app.main import app, verify_service_token


client = TestClient(app)


def test_health_endpoint_requires_service_token(monkeypatch) -> None:
    monkeypatch.setenv("FABRITRACK_AI_SERVICE_TOKEN", "test-secret")

    assert client.get("/internal/health").status_code == 401
    assert client.get("/internal/health", headers={"X-Service-Token": "wrong"}).status_code == 401

    response = client.get("/internal/health", headers={"X-Service-Token": "test-secret"})
    assert response.status_code == 200
    assert response.json() == {"status": "ok", "service": "fabritrack-ai"}


def test_health_endpoint_fails_closed_without_configured_secret(monkeypatch) -> None:
    monkeypatch.delenv("FABRITRACK_AI_SERVICE_TOKEN", raising=False)

    response = client.get("/internal/health", headers={"X-Service-Token": "anything"})
    assert response.status_code == 401
