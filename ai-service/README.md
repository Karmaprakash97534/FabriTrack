# FabriTrack AI Service

Private Python service foundation for future AI decision-support features.

## Current scope

- FastAPI application with a minimal liveness endpoint at `GET /internal/health`.
- No ERP database connection, model provider, customer data, or business mutation.
- Intended to be called by the authenticated Spring Boot backend only; do not expose publicly without service authentication and network restrictions.

## Local development

Requires Python 3.12+.

```bash
cd ai-service
python -m venv .venv
# Windows: .venv\Scripts\activate
# macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8001
```

Health check: `http://127.0.0.1:8001/internal/health`

Run tests:

```bash
python -m pytest -q
```

This is a service foundation only; it does not yet implement an AI assistant, forecasting, or cutting optimization.
