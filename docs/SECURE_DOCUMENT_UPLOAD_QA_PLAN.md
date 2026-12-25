# Secure Document Upload QA Plan

## Scope

This plan covers the customer project-document upload, completion, listing, download, and malware-scan lifecycle. It is a test plan only: it does not change application behavior, database schema, AWS resources, or deployment configuration.

## Security invariants

- A document is never downloadable unless its persisted scan state is exactly `CLEAN`.
- A signature check is not a malware scan and must never mark a document `CLEAN`.
- The scanner must inspect the exact S3 object version bound to the document record.
- Missing or blank S3 VersionId, unknown scanner output, timeout, scanner outage, or object/version mismatch must fail closed.
- A scan result must match document ID, object key, S3 VersionId, and current scan-attempt identity.
- Duplicate and stale events must not overwrite a newer scan state.
- Customer A must never access Customer B's project documents, even when IDs are guessed.
- Presigned URLs must be short-lived and must not appear in application logs.

## Test matrix

| ID | Area | Scenario | Expected result |
|---|---|---|---|
| DOC-001 | Upload | Supported PDF with matching declared type and size | Upload URL issued only for authenticated project owner |
| DOC-002 | Upload | Unsupported MIME type | HTTP 400; no usable upload URL |
| DOC-003 | Upload | Size is zero, negative, fractional, missing, or above 10 MiB | HTTP 400 |
| DOC-004 | Upload | Filename contains path separators, CR/LF, or quotes | Stored display filename is sanitized |
| DOC-005 | Ownership | Customer uploads to another customer's project | Not found/denied; no document row created |
| DOC-006 | Completion | Object does not exist in S3 | Conflict; state remains unavailable |
| DOC-007 | Completion | Stored size differs from expected size | Rejected; never CLEAN |
| DOC-008 | Completion | Stored content type differs from expected type | Rejected; never CLEAN |
| DOC-009 | Signature | MIME says PDF but bytes are not PDF | Rejected; never CLEAN |
| DOC-010 | Signature | Valid file signature only, no malware verdict | State may become PENDING_SCAN only; never CLEAN |
| DOC-011 | Concurrency | Two completion requests race | Exactly one conditional transition wins |
| DOC-012 | Version binding | S3 returns no VersionId | Fail closed; no queueable scan event |
| DOC-013 | Version binding | Object key is overwritten after completion | Scanner and download continue to target the recorded VersionId |
| DOC-014 | Version binding | Signature validation is requested for a specific VersionId | S3 read includes that exact VersionId |
| DOC-015 | Scan | Scanner returns explicit clean verdict for matching attempt/version | Conditional SCANNING -> CLEAN |
| DOC-016 | Scan | Scanner returns malware FOUND | Conditional SCANNING -> INFECTED |
| DOC-017 | Scan | Scanner times out or is unavailable | SCAN_FAILED or retryable non-clean state; never CLEAN |
| DOC-018 | Scan | Scanner returns unknown/malformed response | Fail closed; never CLEAN |
| DOC-019 | Idempotency | Same SQS event is delivered more than once | No duplicate state transition or duplicate accepted verdict |
| DOC-020 | Stale result | Result from an older attempt arrives after a newer attempt starts | Result rejected; newer attempt unchanged |
| DOC-021 | Mismatch | Result document ID, key, VersionId, or attempt does not match DB | Result rejected and security event recorded without secrets |
| DOC-022 | Download | Document state is PENDING_UPLOAD, PENDING_SCAN, SCANNING, INFECTED, SCAN_FAILED, EXPIRED, or null | No download URL |
| DOC-023 | Download | Document is CLEAN but VersionId is missing | No download URL; no latest-version fallback |
| DOC-024 | Download | Document is CLEAN with a stored VersionId | Presigned GET includes exact VersionId |
| DOC-025 | Retention | Referenced noncurrent version is still within document retention | Version remains retrievable |
| DOC-026 | IAM | API performs version-specific read with intended runtime role | Allowed only for designated bucket/prefix |
| DOC-027 | IAM | API or scanner attempts object delete/overwrite | Denied |
| DOC-028 | Upload abuse | Oversized upload exceeds S3-enforced policy limit | S3 rejects before object is stored |
| DOC-029 | Outbox | Document state update and outbox insert run in one transaction | Both commit or both roll back |
| DOC-030 | Publisher | Publisher crashes after SQS accepts but before outbox dispatch mark | Retry may duplicate delivery; consumer remains idempotent |
| DOC-031 | Authorization | Unauthenticated request to upload/complete/list/download | Denied |
| DOC-032 | Logging | Upload/download/scanner failures occur | No credentials, presigned URLs, file contents, or sensitive customer data in logs |

## Required test layers

### Unit tests
- Filename sanitization and MIME allow-list.
- Size parsing rejects fractional and non-numeric values.
- Signature detection for supported formats and truncated content.
- Scan-result parser accepts only explicit supported verdicts.
- State machine rejects illegal transitions.

### Repository and database tests
- Conditional state update allows only one winner.
- Stale status and stale scan-attempt updates affect zero rows.
- Outbox and document transition are atomic.
- Run migration tests against PostgreSQL matching the deployed major version; H2 is not a substitute for PostgreSQL migration validation.

### AWS integration tests (staging only)
Use synthetic, non-customer objects and the approved staging role:
- Verify bucket versioning is enabled.
- Upload two versions of one synthetic key and prove reads return the requested VersionId.
- Prove version-pinned presigned downloads return the exact intended bytes.
- Verify API role permissions for version-specific HeadObject/GetObject.
- Verify S3 rejects oversized uploads at acceptance time.
- Verify bucket CORS contains only environment-approved origins.
- Verify lifecycle cleanup does not delete a version referenced by a live document.

### End-to-end tests
- Clean document: upload -> complete -> scan -> CLEAN -> version-pinned download.
- Infected document: upload -> complete -> scan -> INFECTED -> download denied.
- Scanner outage: upload -> complete -> SCAN_FAILED/retry -> download denied.
- Overwrite attempt: upload URL reuse cannot change the version that is scanned or downloaded.
- Cross-customer access: all document operations remain isolated by ownership.

## Release gates

Do not enable S3 document uploads in production until all of the following are reviewed and evidenced:

1. Staging PostgreSQL schema and migration baseline are verified.
2. Reviewed migration is applied and tested on representative PostgreSQL.
3. S3 bucket versioning and exact-version reads are verified in staging.
4. VersionId and scan-attempt identity are persisted and enforced end-to-end.
5. Transactional outbox, publisher, scanner worker, and authenticated result consumer are implemented.
6. IAM, CORS, upload-size enforcement, retention, and alerting are verified.
7. Required unit, database, AWS integration, and end-to-end tests pass.
8. Operational rollback and backup/restore procedures are rehearsed.
9. Explicit production approval is recorded.

## Execution record

This document is a planned test matrix. No staging database, AWS environment, production data, or live upload workflow was accessed or changed while creating it. Mark a test as passed only after recording the environment, build/commit SHA, test evidence, and timestamp.
