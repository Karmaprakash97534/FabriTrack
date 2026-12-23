# FabriTrack DSA and AWS roadmap

## Purpose

Improve search, enquiry triage, workshop discovery, file handling and operational reliability without interrupting the existing Render-hosted production application.

This document is an implementation plan, not evidence that AWS resources have been created. Do not claim an AWS integration is live until it has credentials, infrastructure, automated tests and production verification.

## DSA and application algorithms

1. **Search and filtering:** use database indexes and bounded pagination for customer, enquiry, quotation and project lookups. Avoid loading every record into application memory for large datasets.
2. **Enquiry priority:** define a transparent score from age, requested service, location coverage and urgency. Use a priority queue only for an actual queue-processing workflow; persist the business priority so it is stable between requests.
3. **Workshop matching:** rank eligible workshops by trade/speciality and service area. Add availability and capacity only when those fields are collected and verified. Do not expose private workshop contact details to public users.
4. **Sorting:** use stable sorting for admin lists and deterministic tie-breakers such as creation time and record ID.
5. **Caching:** cache only safe, frequently-read reference data with an explicit expiry and invalidation strategy. Never cache private customer responses across sessions.

## AWS service mapping

| Service | Proposed FabriTrack use | Prerequisites |
| --- | --- | --- |
| Amazon S3 | Private project drawings, images and generated PDFs | Private bucket, least-privilege IAM, short-lived signed URLs, file size/type validation, retention policy |
| Amazon SES | Enquiry, quotation and project email notifications | Verified sender/domain, production access, consent and bounce handling |
| Amazon SQS | Asynchronous email and document-processing jobs | Idempotent consumers, retry/backoff, dead-letter queue and monitoring |
| Amazon CloudWatch | Application logs, metrics and alarms | Structured logs, secret redaction, retention and alert thresholds |
| Amazon RDS for PostgreSQL | Managed relational database if/when migration is justified | Migration rehearsal, backup/restore test, connection/security configuration and rollback plan |
| AWS WAF / CloudFront | Edge protection and static asset delivery if needed | Architecture review, DNS/TLS plan, cost review and cache policy |

## Staged rollout

- **Stage 0 — baseline:** capture current Render behaviour, test suite, latency, data volume, hosting cost and recovery process.
- **Stage 1 — DSA:** add paginated indexed search and transparent enquiry/workshop ranking; cover tie cases and empty results with unit and integration tests.
- **Stage 2 — S3:** implement private file storage behind a storage interface; keep local/test storage available. Test access control and file validation.
- **Stage 3 — SES/SQS:** move notifications to background jobs with retries, idempotency and a dead-letter queue.
- **Stage 4 — observability:** add structured logs, health metrics and actionable alarms; redact credentials and personal data.
- **Stage 5 — database decision:** compare current Render database and AWS RDS costs and operational needs. Migrate only after rehearsal, backup verification and rollback planning.

## Security and cost guardrails

- Never commit AWS access keys, database passwords or OAuth secrets.
- Prefer IAM roles and least privilege; separate development, staging and production.
- Keep customer files private and authorize access against the signed-in customer's ownership.
- Set budgets and billing alerts before provisioning billable resources.
- Review region, storage, requests, data transfer, database uptime and email volume costs.
- Do not move the live application or customer data without explicit owner approval.

## Verification checklist

- Unit tests for ranking, ordering, pagination and tie-breaking.
- API tests for authorization, customer ownership, invalid file types and oversized uploads.
- Retry, duplicate-message and dead-letter queue tests for asynchronous jobs.
- S3 private-access and signed-URL expiry tests.
- Database backup restore rehearsal and documented rollback.
- Production smoke tests and monitoring checks after each approved release.
