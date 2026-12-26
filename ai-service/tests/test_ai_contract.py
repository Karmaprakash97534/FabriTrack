import pytest
from fastapi.testclient import TestClient

from app.main import app


@pytest.fixture()
def client(monkeypatch):
    monkeypatch.setenv("FABRITRACK_AI_SERVICE_TOKEN", "ci-test-token")
    return TestClient(app)


def auth_headers():
    return {"X-Service-Token": "ci-test-token"}


def test_health_requires_service_token(client):
    response = client.get("/internal/health")
    assert response.status_code == 401


def test_health_returns_ok_with_service_token(client):
    response = client.get("/internal/health", headers=auth_headers())
    assert response.status_code == 200
    assert response.json() == {"status": "ok", "service": "fabritrack-ai"}


def test_stock_risk_identifies_low_and_sufficient_stock(client):
    payload = {
        "items": [
            {"sku": "STEEL-01", "name": "Steel Rod", "unit": "kg", "current_stock": 5, "reorder_level": 10},
            {"sku": "BOLT-02", "name": "Bolt", "unit": "pcs", "current_stock": 25, "reorder_level": 10},
        ]
    }
    response = client.post("/internal/stock-risk", json=payload, headers=auth_headers())

    assert response.status_code == 200
    body = response.json()
    assert body["item_count"] == 2
    assert body["low_stock_count"] == 1
    assert body["results"][0]["stock_status"] == "LOW"
    assert body["results"][0]["suggested_reorder_qty"] == "5.000"
    assert body["results"][1]["stock_status"] == "OK"


def test_quality_risk_rejects_impossible_rejected_quantity(client):
    payload = {
        "product_code": "FRAME-01",
        "samples": [{"batch_reference": "B-100", "inspected_quantity": 10, "rejected_quantity": 11}],
    }
    response = client.post("/internal/quality-risk", json=payload, headers=auth_headers())
    assert response.status_code == 422


def test_quality_risk_returns_rule_based_decision_support(client):
    payload = {
        "product_code": "FRAME-01",
        "samples": [
            {"batch_reference": "B-100", "inspected_quantity": 100, "rejected_quantity": 2},
            {"batch_reference": "B-101", "inspected_quantity": 100, "rejected_quantity": 8},
        ],
    }
    response = client.post("/internal/quality-risk", json=payload, headers=auth_headers())

    assert response.status_code == 200
    body = response.json()
    assert body["product_code"] == "FRAME-01"
    assert body["rejection_rate_pct"] == "5.00"
    assert body["trend"] == "WORSENING"
    assert body["risk_level"] in {"LOW", "MEDIUM", "HIGH"}
    assert body["recommended_actions"]


def test_cutting_plan_respects_stock_length_and_kerf(client):
    payload = {
        "unit": "MM",
        "stock_length": 1000,
        "kerf": 3,
        "cuts": [
            {"length": 400, "quantity": 2},
            {"length": 200, "quantity": 1},
        ],
    }
    response = client.post("/internal/cutting-plan", json=payload, headers=auth_headers())

    assert response.status_code == 200
    body = response.json()
    assert body["algorithm"] == "first-fit-decreasing"
    assert body["pieces_requested"] == 3
    assert body["bars_used"] == 2
    assert body["total_cut_length"] == "1000"
    assert body["total_kerf_loss"] == "3"
