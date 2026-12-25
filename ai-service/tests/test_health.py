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


def test_cutting_plan_packs_cuts_and_reports_kerf_and_remnant(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {
        "stock_length": "6000",
        "kerf": "3",
        "cuts": [
            {"length": "3000", "quantity": 2},
            {"length": "2000", "quantity": 1}
        ]
    }
    response = client.post("/internal/cutting-plan", json=payload, headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["algorithm"] == "first-fit-decreasing"
    assert data["optimality"] == "heuristic"
    assert data["bars_used"] == 2
    assert data["pieces_requested"] == 3
    assert data["total_cut_length"] == "8000"
    assert data["total_kerf_loss"] == "3"
    assert data["total_remnant"] == "3997"
    assert data["material_utilization_pct"] == "66.67"
    assert sum(pattern["pieces"] for pattern in data["patterns"]) == 3
    assert "Verify machine limits" in data["note"]


def test_cutting_plan_requires_authentication_and_valid_lengths(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"stock_length": "6000", "kerf": "3",
               "cuts": [{"length": "6001", "quantity": 1}]}
    assert client.post("/internal/cutting-plan", json=payload).status_code == 401
    assert client.post("/internal/cutting-plan", json=payload, headers=headers).status_code == 422


def test_cutting_plan_rejects_more_than_2000_individual_cuts(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"stock_length": "6000", "kerf": "3",
               "cuts": [{"length": "100", "quantity": 1000},
                        {"length": "200", "quantity": 1001}]}
    response = client.post("/internal/cutting-plan", json=payload, headers=headers)
    assert response.status_code == 422


def test_cutting_plan_allows_single_cut_equal_to_full_stock_length(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"stock_length": "6000", "kerf": "3",
               "cuts": [{"length": "6000", "quantity": 1}]}
    response = client.post("/internal/cutting-plan", json=payload, headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["bars_used"] == 1
    assert data["total_kerf_loss"] == "0"
    assert data["total_remnant"] == "0"


def test_cutting_plan_returns_explicit_measurement_unit(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"unit": "IN", "stock_length": "120", "kerf": "0.125",
               "cuts": [{"length": "48", "quantity": 2}]}
    response = client.post("/internal/cutting-plan", json=payload, headers=headers)
    assert response.status_code == 200
    assert response.json()["unit"] == "IN"


def test_cutting_plan_rejects_unknown_measurement_unit(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"unit": "YARDS", "stock_length": "6000", "kerf": "3",
               "cuts": [{"length": "1000", "quantity": 1}]}
    response = client.post("/internal/cutting-plan", json=payload, headers=headers)
    assert response.status_code == 422



def test_quality_risk_scores_rejection_and_worsening_trend(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"product_code": "STEEL-GATE-01", "samples": [
        {"batch_reference": "B-001", "inspected_quantity": "100", "rejected_quantity": "2"},
        {"batch_reference": "B-002", "inspected_quantity": "100", "rejected_quantity": "8"}
    ]}
    response = client.post("/internal/quality-risk", json=payload, headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["product_code"] == "STEEL-GATE-01"
    assert data["rejection_rate_pct"] == "5.00"
    assert data["trend"] == "WORSENING"
    assert data["risk_score"] == "35.00"
    assert data["risk_level"] == "HIGH"
    assert len(data["recommended_actions"]) == 2


def test_quality_risk_requires_service_authentication(monkeypatch) -> None:
    auth(monkeypatch)
    payload = {"product_code": "PANEL-01", "samples": [
        {"batch_reference": "B-001", "inspected_quantity": "10", "rejected_quantity": "0"}
    ]}
    assert client.post("/internal/quality-risk", json=payload).status_code == 401


def test_quality_risk_rejects_invalid_rejected_quantity(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"product_code": "PANEL-01", "samples": [
        {"batch_reference": "B-001", "inspected_quantity": "5", "rejected_quantity": "6"}
    ]}
    response = client.post("/internal/quality-risk", json=payload, headers=headers)
    assert response.status_code == 422


def test_quality_risk_handles_zero_defects_without_mutation(monkeypatch) -> None:
    headers = auth(monkeypatch)
    payload = {"product_code": "AL-FRAME-02", "samples": [
        {"batch_reference": "B-010", "inspected_quantity": "20", "rejected_quantity": "0"}
    ]}
    response = client.post("/internal/quality-risk", json=payload, headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["risk_level"] == "LOW"
    assert data["risk_score"] == "0.00"
    assert data["trend"] == "INSUFFICIENT_HISTORY"
    assert data["rejected_quantity"] == "0"
