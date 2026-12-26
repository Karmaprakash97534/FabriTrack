# FabriTrack AI Service

Private Python decision-support service. It receives only the structured facts explicitly sent by the Spring Boot backend and does not connect to the ERP database.

## Current endpoints

- `GET /internal/health`: authenticated liveness check.
- `POST /internal/stock-risk`: authenticated, deterministic low-stock analysis.
  - Accepts 1–500 material rows with SKU, name, unit, current stock and reorder level.
  - Marks an item LOW when current stock is below its reorder level.
  - Suggests only the quantity needed to reach the configured reorder level.
  - Does not create purchase orders, change stock, or persist submitted data.
- Both endpoints require `X-Service-Token`. The expected value is read from `FABRITRACK_AI_SERVICE_TOKEN`; the service fails closed if it is unset.

The stock-risk endpoint is a transparent rule-based baseline, not a trained AI/forecasting model. Suggestions must be reviewed by authorized staff before action.

## Local development

Requires Python 3.12+.

```bash
cd ai-service
python -m venv .venv
# Windows: .venv\\Scripts\\activate
# macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt
# Set FABRITRACK_AI_SERVICE_TOKEN in your local environment before starting.
uvicorn app.main:app --reload --port 8001
```

Health check: `GET http://127.0.0.1:8001/internal/health` with `X-Service-Token`.

Stock-risk request example:

```json
{
  "items": [
    {
      "sku": "PLY-18",
      "name": "18mm plywood",
      "unit": "sheet",
      "current_stock": "3",
      "reorder_level": "8"
    }
  ]
}
```

Run tests:

```bash
python -m pytest -q
```

The service has no ERP database connection and does not perform business transactions.


## AI cutting plan (decision support)

- `POST /internal/cutting-plan` accepts a stock length, saw kerf and cut-length quantities.
- Returns a first-fit-decreasing 1D cutting pattern, stock bars required, saw kerf loss, remaining offcut and material utilization.
- Supports up to 500 cut lines and 2,000 individual pieces per request.
- This is a deterministic heuristic, not a guarantee of a globally optimal plan. Confirm machine limits, tolerances, grain direction and remnant reuse before cutting.
- The endpoint is authenticated with the same `X-Service-Token` as the other private AI endpoints. It does not access or mutate ERP data.


## AI quality-risk assessment (rule-based)

- `POST /internal/quality-risk` accepts a product code and 1–100 inspection batch summaries.
- Validates positive inspected quantities and rejects any batch where rejected quantity exceeds inspected quantity.
- Returns aggregate rejection rate, recent-vs-previous trend, a transparent risk score/level, and suggested review actions.
- Requires `X-Service-Token`; does not write QC records, quarantine stock, or change production status.
- This is a rule-based screening aid, not a trained model or a substitute for physical inspection. Use only representative, correctly ordered batch history.
