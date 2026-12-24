# FabriTrack AI Service

Private Python service foundation for future AI decision-support features.

## Current scope

- FastAPI liveness endpoint at `GET /internal/health`.
- The endpoint requires the `X-Service-Token` header.
- The expected token is read from `FABRITRACK_AI_SERVICE_TOKEN`; requests fail closed if it is unset.
- No ERP database connection, model provider, customer data, or business mutation.

## Local development

Requires Python 3.12+.

```bash
cd ai-service
python -m venv .venv
# Windows: .venv\Scripts\activate
# macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt
# Set FABRITRACK_AI_SERVICE_TOKEN in your local environment before starting.
uvicorn app.main:app --reload --port 8001
```

Health check: `GET http://127.0.0.1:8001/internal/health` with `X-Service-Token`.

Run tests:

```bash
python -m pytest -q
```

This is a service foundation only; it does not yet implement an AI assistant, forecasting, or cutting optimization.
