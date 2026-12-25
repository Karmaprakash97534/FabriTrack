# FabriTrack ERP QA Testing Strategy

This document defines a safe, incremental QA framework for the public website and the ERP backend.

## Current application stack

- Frontend: React 18 and Vite 6.
- Backend: Java 17, Spring Boot 3.3.5, Spring Security and Spring Data JPA.
- Database: PostgreSQL for hosted deployment; H2 is available for local/test use.
- Existing backend test framework: JUnit 5 through spring-boot-starter-test.
- Existing CI: GitHub Actions runs backend Maven tests and the frontend production build.

## QA tool stack

| Test layer | Tool | Intended use |
|---|---|---|
| UI / end-to-end | Playwright + JavaScript | Public pages, login, customer and admin workflows |
| Backend / unit and integration | JUnit 5 + Spring Boot Test | Services, validation, security and repository behavior |
| API | Postman initially; REST Assured for automated API suites | Positive, negative, authorization and response-schema tests |
| Database | SQL + DBeaver | Read-only verification of test data, ownership and inventory/project consistency |
| Performance | k6 | Low-volume smoke checks first; load tests only with written approval |
| Security | OWASP ZAP baseline | Passive baseline scan; authenticated/active scans only in a dedicated test environment |
| Defect tracking | GitHub Issues | Repro steps, severity, evidence and retest status |
| CI | GitHub Actions | Run repeatable checks on pull requests and manual smoke runs |

## Added starter assets

- `qa/playwright/`: Playwright smoke tests for the public homepage and login route.
- `qa/k6/public-smoke.js`: low-volume HTTP smoke/performance script for the public homepage and login route.

These are starter checks, not proof that every ERP module is defect-free. They deliberately avoid submitting enquiries, creating accounts, changing projects, or touching customer records.

## Run Playwright locally

Requirements: Node.js 20+.

```bash
cd qa/playwright
npm install
npx playwright install chromium
npm test
```

Override the target only when testing an approved environment:

```bash
# PowerShell
$env:BASE_URL = "https://your-approved-test-host"
npm test
```

## Run k6 locally

Install k6, then run:

```bash
k6 run qa/k6/public-smoke.js
```

To use an approved non-production environment:

```bash
k6 run -e BASE_URL=https://your-approved-test-host qa/k6/public-smoke.js
```

The included k6 profile is intentionally small (2 virtual users for 30 seconds). Do not increase load or run stress tests against production without explicit authorization and an agreed test window.

## ERP functional test coverage to build next

1. Authentication: valid/invalid login, logout, session expiry, role access and direct URL protection.
2. Customer: registration, sign-in, ownership boundaries and customer portal visibility.
3. Enquiries: required fields, invalid input, duplicate submissions and server-side validation.
4. Quotations: totals, PDF generation, customer ownership and unauthorized access.
5. Projects: status transitions, progress updates, feedback and audit consistency.
6. Admin analytics: totals and status breakdowns match persisted test data.
7. Security: IDOR/ownership checks, input validation, CSRF/session behavior and security headers.
8. Reliability: restart behavior, database persistence and backup/restore verification.

## API and database test rules

- First inventory the actual controller routes and DTO contracts before writing endpoint-specific Postman or REST Assured assertions.
- Use synthetic test accounts and test data only.
- Never commit credentials, tokens, customer data or production database connection strings.
- Prefer a dedicated test database. Database checks should be read-only unless a test explicitly owns its fixture.
- Do not assume PostgreSQL transaction support or production persistence configuration without verifying the deployed database topology.
- Record each defect with environment, preconditions, exact steps, expected/actual result, severity, evidence and retest result.

## CI and release gates

The existing CI continues to run Maven tests and the frontend build. The new browser and k6 assets are opt-in starter tools; they should be connected to CI after the target environment and test-data strategy are agreed. A passing smoke suite does not replace authenticated role-based testing, API contract coverage, database verification or a security review.
