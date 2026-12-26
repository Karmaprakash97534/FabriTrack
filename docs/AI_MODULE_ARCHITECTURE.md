# FabriTrack AI Module — Phase 1 Architecture

## Status
Planning baseline only. This document does not claim that AI features are implemented or production-ready.
All work remains on `feature/manufacturing-erp-foundation`. Do not merge or deploy without explicit release approval.

## Existing application baseline
- Frontend: React 18.3.1 + Vite 6.
- Core backend: Java 17 + Spring Boot 3.3.5, Spring Security, Spring Data JPA.
- Database: PostgreSQL in hosted environments; H2 is available for local/test use.
- Current container build packages the React frontend into the Spring Boot application.
- No Python AI service or AI-specific runtime dependency was found in the current feature-branch tree during this audit.

## Architecture decision
Keep Spring Boot as the system of record and authorization boundary. Add a separate Python 3.11+ FastAPI service for computation and model inference. The browser must never call the AI service directly and the AI service must not connect directly to the ERP database.

Request flow:
1. Authenticated React user calls a Spring Boot AI endpoint.
2. Spring Boot enforces the existing user/session/role and CSRF rules.
3. Spring Boot reads only the minimum ERP data needed and sends a bounded request to the private AI service.
4. FastAPI validates the request and returns a typed recommendation with assumptions, confidence/limitations, and an explanation.
5. Spring Boot returns the result to React. No inventory, invoice, payment, production-order, or dispatch mutation is performed by an AI response.

## Phase 1 scope
### A. FabriTrack AI Assistant (read-only)
- Answer a small allow-listed set of questions about current stock, open production orders, pending purchase orders, and dispatch status.
- Use structured facts supplied by Spring Boot; do not let the language model generate SQL or unrestricted database queries.
- Clearly show the data timestamp and say when the requested data is unavailable.
- Never expose one customer's/company's records to another tenant when multi-company support is introduced.

### B. Stock risk / replenishment recommendations
- Start with deterministic rules using stock on hand, recent consumption, open purchase quantities, and lead-time values where available.
- Return suggested reorder quantity and reason; do not create a purchase order automatically.
- Machine-learning forecasting should be enabled only after sufficient clean, dated historical transactions are available and evaluated against a baseline.

### C. Cutting optimization (decision-support)
- Use Google OR-Tools or a comparable constraint solver for 1D/2D cutting plans.
- Require explicit dimensions, kerf, stock lengths/sheet sizes, grain/rotation rules, and usable offcut rules.
- Return a proposed plan, expected waste, and assumptions. A supervisor must approve it before any stock movement or job-card update.
- Treat furniture sheet nesting and steel/aluminium bar cutting as separate constraint profiles.

## Proposed service boundaries
- Spring Boot owns authentication, authorization, tenant scoping, ERP reads/writes, audit records, and business validation.
- FastAPI owns validated AI/optimization requests and pure calculations.
- PostgreSQL remains the sole authoritative ERP data store.
- Redis/background workers are optional later additions; do not add them until a measured asynchronous workload requires them.
- Ollama/local LLM or a hosted LLM provider is a replaceable adapter. No provider secret may be committed to Git.

## Proposed internal API contract (not implemented yet)
- `GET /internal/health` — liveness only; must not reveal secrets or configuration.
- `POST /v1/assistant/answer` — allow-listed question intent plus bounded structured context; read-only.
- `POST /v1/stock/replenishment` — material/consumption/lead-time facts; returns suggestions only.
- `POST /v1/cutting/optimize` — validated stock and cut dimensions; returns a proposed cutting plan only.

All request/response models must be versioned and validated. Apply request-size limits, timeouts, rate limits, safe error messages, and service-to-service authentication.

## Data quality and model evaluation
- Do not claim predictive accuracy without a representative historical dataset and a held-out evaluation.
- Compare forecasting against simple baselines (for example, moving average or reorder-point rules).
- Track forecast error, recommendation acceptance, cutting waste before/after, and failure/timeout rates.
- Keep model outputs and prompt/context versions auditable without logging passwords, secrets, or unnecessary personal/customer data.

## Security and operational gates
- AI endpoints must require authenticated ERP access and the same role/tenant checks as the underlying data.
- AI service must be private to the application network or protected with service authentication; never expose an unauthenticated inference endpoint publicly.
- Validate and bound all inputs; treat uploaded text and model output as untrusted.
- No autonomous writes, payments, invoice generation, stock deductions, purchase orders, or dispatch actions.
- Set explicit provider budget limits and usage monitoring before enabling any paid LLM API.
- Test degraded behavior when the model/service is unavailable; core ERP workflows must continue to work.
- Add unit, contract, authorization, prompt-injection, timeout, and integration tests before enabling a feature.

## Delivery sequence
1. Confirm and test the existing ERP release baseline separately from AI work.
2. Add FastAPI health endpoint, typed schemas, service authentication, and contract tests.
3. Add read-only Assistant intents backed by Spring Boot structured context.
4. Add deterministic stock risk recommendations and tests.
5. Add cutting optimization solver with domain-specific test cases.
6. Add UI panels, auditability, usage controls, and staging evaluation.
7. Consider ML forecasting and image-based QC only after suitable datasets and measurable acceptance criteria exist.

## Explicit non-goals for the first release
- No direct AI database access.
- No unrestricted natural-language-to-SQL.
- No automatic business transactions or stock changes.
- No claim that all eight proposed AI features are delivered by Phase 1.
- No production deployment or merge without explicit owner approval.
