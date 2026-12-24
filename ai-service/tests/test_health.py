from fastapi.testclient import TestClient

from app.main import app


client = TestClient(app)


def auth(monkeypatch):
    monkeypatch.setenv("FABRITRACK_AI_SERVICE_TOKEN", "test-secret")
    return {"X-Service-Token": "test-secret"}


def test_health_endpoint_requires_service_token(monkeypatch) -> None:
    headers = auth(monkeypatch)
    assert client.get("/internal/health").status_code == 401
    assert client.get("/internal/health", headers={"X-Service-Token": "wrong"}).status_code == 401
    response = client.get("/internal/health", headers=headers)
    assert response.status_code == 200
    assert response.json() == {"status": "ok", "service": "fabritrack-ai"}


def test_health_endpoint_fails_closed_without_configured_secret(monkeypatch) -> None:
    monkeypatch.delenv("FABRITRACK_AI_SERVICE_TOKEN", raising=False)
    response = client.get("/internal/health", headers={"X-Service-Token": "anything"})
    assert response.status_code == 401


def test_stock_risk_returns_shortage_without_mutating_data(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"items": [
        {"sku": "PLY-18", "name": "18mm plywood", "unit": "sheet",
         "current_stock": "3", "reorder_level": "8"},
        {"sku": "MS-25", "name": "25mm steel", "unit": "kg",
         "current_stock": "12", "reorder_level": "10"},
        {"sku": "AL-01", "name": "Aluminium section", "unit": "m",
         "current_stock": "0", "reorder_level": "0"}
    ]}
    response = client.post("/internal/stock-risk", json=payload, headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["item_count"] == 3
    assert data["low_stock_count"] == 2
    assert data["results"][0]["stock_status"] == "LOW"
    assert data["results"][0]["suggested_reorder_qty"] == "5.000"
    assert data["results"][1]["stock_status"] == "OK"
    assert data["results"][1]["suggested_reorder_qty"] == "0.000"
    assert data["results"][2]["stock_status"] == "LOW"  # ERP dashboard treats stock at reorder level as low
    assert data["results"][2]["suggested_reorder_qty"] == "0.000"
    assert "before creating a purchase order" in data["note"]


def test_stock_risk_requires_service_token(monkeypatch) -> None:
    auth(monkeypatch)
    response = client.post("/internal/stock-risk", json={"items": []})
    assert response.status_code == 401


def test_stock_risk_rejects_negative_or_empty_stock_data(monkeypatch) -> None:
    headers = auth(monkeypatch)
    negative = {"items": [{"sku": "X", "name": "Test", "unit": "kg",
                           "current_stock": "-1", "reorder_level": "2"}]}
    empty = {"items": []}
    assert client.post("/internal/stock-risk", json=negative, headers=headers).status_code == 422
    assert client.post("/internal/stock-risk", json=empty, headers=headers).status_code == 422


def test_stock_at_reorder_level_is_flagged_consistently(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"items": [{"sku": "PLY-18", "name": "Plywood", "unit": "sheet",
                           "current_stock": "5", "reorder_level": "5"}]}
    response = client.post("/internal/stock-risk", json=payload, headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["low_stock_count"] == 1
    assert data["results"][0]["stock_status"] == "LOW"
    assert data["results"][0]["suggested_reorder_qty"] == "0.000"
