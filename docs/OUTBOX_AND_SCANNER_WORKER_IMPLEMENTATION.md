# Transactional Outbox and Document Scanner Worker

## Current implementation boundary

The application currently has a document scan status model and a dedicated SQS queue/DLQ in Terraform. There is no outbox table, SQS producer, scanner worker, or scan-result consumer yet. The application uses `spring.jpa.hibernate.ddl-auto=update`, and the deployed PostgreSQL schema has not been inspected. Do not activate an outbox entity or enable S3 while that remains unresolved.

## Required rollout order

1. Obtain a sanitized schema-only dump from the actual staging PostgreSQL database and confirm the migration baseline with the database owner. Never commit credentials, customer data, or production dumps.
2. Introduce Flyway with an explicitly reviewed baseline strategy. Test against a disposable PostgreSQL instance matching the deployed version; do not rely on H2 as proof of PostgreSQL compatibility.
3. Add versioned migrations for document scan status and the outbox table. Backfill legacy documents to an untrusted state; never map legacy `verified=true` directly to `CLEAN`.
4. Deploy the schema migration before application code that requires the new columns. Move Hibernate schema handling from `update` to `validate` only after the migration is proven in staging.
5. Add an outbox writer in the same database transaction that moves a document from `PENDING_UPLOAD` to `PENDING_SCAN`. The outbox row and document state must commit or roll back together.
6. Add a publisher that claims due outbox rows with a short database transaction, publishes to the dedicated document-scan SQS queue, and marks rows dispatched only after SQS accepts the message. Use bounded retries, backoff, and a terminal alert state. Expect at-least-once delivery.
7. Deploy an isolated scanner worker with no public HTTP endpoint. It consumes the scan queue, downloads the exact object version, scans a bounded temporary copy, and emits a result event. It must not modify or delete the source object.
8. Add an authenticated result consumer that performs a conditional database transition. Only the matching document and object version in `SCANNING` may transition to `CLEAN`, `INFECTED`, or `SCAN_FAILED`. A duplicate or stale result must be harmless.
9. Enable the workflow in staging, run integration and failure-injection tests, review logs/alerts and restore procedures, then seek explicit production approval.

## Exact S3 object-version binding (required before worker code)

The current document entity and upload-completion path do not yet persist an S3 `versionId`. Do not implement or enable a worker against only the object key: a later PUT to the same key could otherwise cause the worker to scan different bytes from those associated with the document record.

Before enabling the worker, make these coordinated changes in a reviewed PostgreSQL migration and application release:

- Enable and verify bucket versioning in the target environment; reject a missing or blank S3 version ID.
- On upload completion, obtain the object's `versionId` from the S3 response and persist it with the document using a conditional state update. Do not treat ETag as a version identifier or a guaranteed content hash.
- Add a non-null version binding for newly completed uploads (legacy rows remain untrusted and unscannable until explicitly re-uploaded or safely revalidated).
- Include the persisted version ID in the outbox payload and SQS message. The worker must call `GetObject` with both the server-configured bucket, opaque key, and exact `versionId`.
- Before accepting a result, compare document ID, object key, version ID, scan attempt/event ID, and expected `SCANNING` state. Persist the scan attempt identity so a delayed result from an older retry cannot classify a newer attempt.
- Use a database compare-and-set update that includes the expected version and attempt identity, not only document ID and status.
- Test overwrite-after-completion, missing version ID, duplicate delivery, delayed old result, and a newer upload/scan attempt before any staging enablement.

A bucket versioning setting in Terraform is not proof that the deployed bucket has versioning enabled or that every stored object has a version ID. Verify the actual staging bucket configuration and object metadata through the approved operator workflow. Do not print or commit credentials.

## Proposed outbox record

The eventual migration should create an outbox table with at least:

- `id`: generated primary key
- `event_id`: unique immutable UUID for idempotency
- `aggregate_type` and `aggregate_id`: document identity
- `event_type`: e.g. `DOCUMENT_SCAN_REQUESTED`
- `payload`: minimal JSON containing document ID, opaque object key, and S3 version ID; no customer secrets
- `status`: `PENDING`, `DISPATCHED`, `RETRY`, `DEAD`
- `attempt_count`, `next_attempt_at`, `created_at`, `dispatched_at`, `last_error_code`

Add indexes for pending dispatch scans and a unique constraint on `event_id`. Do not put presigned URLs or credentials in the payload.

## Scanner message contract

The SQS message should contain a schema version, event ID, document ID, opaque S3 object key, and exact S3 version ID. Validate every field and reject unknown schema versions safely. Never accept an arbitrary bucket or URL from the message.

The worker must:
- use workload IAM roles, not static AWS keys;
- read only the designated private bucket/prefix and exact object version;
- enforce configured maximum object size, scan timeout, CPU, memory, and temporary disk limits;
- use a maintained ClamAV engine and signature database, recording engine/signature versions and scan timestamp;
- treat timeout, engine unavailable, malformed input, and internal errors as non-clean; never fail open;
- never execute or render uploaded content;
- avoid logging file contents, customer details, presigned URLs, or secrets;
- be idempotent for repeated event IDs and object versions;
- extend SQS visibility only while actively processing and rely on DLQ/alerts after bounded failures.

## Result transition rules

- Clean scan: conditional `SCANNING -> CLEAN`.
- Malware detected: conditional `SCANNING -> INFECTED`.
- Scanner unavailable/timeout/unsupported result: conditional `SCANNING -> SCAN_FAILED`.
- Only `CLEAN` may be listed or downloaded.
- Duplicate, stale, mismatched-document, or mismatched-object-version results must not change state.
- A rescan must create a new scan attempt/version; never silently overwrite a prior result.

## Required tests before enablement

- PostgreSQL migration from a representative sanitized staging schema.
- Outbox row is committed exactly when the document state transition commits.
- Publisher crash before send, after send but before marking dispatched, and retry after timeout.
- Duplicate SQS delivery and duplicate result delivery.
- Exact object-version mismatch and document ownership mismatch.
- Clean, infected, timeout, unavailable engine, corrupt file, oversized file, and unsupported type.
- Only CLEAN can be downloaded; every other state is denied.
- SQS visibility timeout, DLQ redrive, alerting, worker resource limits, and cleanup/scan race behavior.
- Backup/restore rehearsal and operational rollback.

## Security and rollout guardrails

- Keep S3 disabled until the database migration, producer, scanner, result consumer, IAM roles, and tests are deployed together.
- Do not grant the scanner worker S3 write or delete permissions.
- Do not grant the API runtime broad SQS consume permissions; producer is send-only.
- Do not apply Terraform or provision AWS resources as part of this code change.
- Do not merge or deploy this foundation solely because CI is green; schema and runtime integration remain release blockers.
