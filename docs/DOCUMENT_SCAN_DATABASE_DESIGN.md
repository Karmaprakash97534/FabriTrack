# Document Scan Database Design (Review Draft)

> Status: design only. This is not a Flyway migration and has not been run against staging or production. Do not copy this into a live database without schema-owner review, a verified baseline, and an approved rollout.

## Why this design is needed

A document ID and S3 object key alone do not identify immutable file bytes. A safe scan result must be bound to the exact S3 object version and the specific scan attempt. The current application does not yet persist either value, and the deployed PostgreSQL schema has not been inspected.

## Proposed additions to project_documents

| Column | Proposed type | Nullability during rollout | Purpose |
|---|---|---|---|
| s3_version_id | varchar(1024) | nullable for legacy rows | Exact immutable S3 object version returned after upload completion |
| scan_attempt_id | uuid | nullable until a scan is claimed | Unique identity for the active scan attempt |
| scan_engine | varchar(80) | nullable | Scanner implementation identifier |
| scan_engine_version | varchar(80) | nullable | Engine version used for the verdict |
| signature_database_version | varchar(120) | nullable | Malware signature database version |
| scanned_at | timestamptz | nullable | Time the scan verdict was produced |
| scan_error_code | varchar(80) | nullable | Bounded, non-sensitive failure category; never raw exception text |

Do not make legacy rows CLEAN as part of this change. Legacy rows without a verified S3 version remain untrusted and unavailable for download. Do not infer version IDs from ETags.

## Scan attempt binding

When a worker successfully claims a PENDING_SCAN document, the database operation should atomically:

1. Confirm the document is still PENDING_SCAN.
2. Confirm its persisted S3 version ID is non-null and non-empty.
3. Set status to SCANNING.
4. Generate and persist a fresh scan_attempt_id.
5. Clear prior attempt-specific verdict metadata.

The claim operation must return the document ID, opaque object key, exact version ID, and new attempt ID from the committed row. Do not accept bucket names or arbitrary URLs from queue messages; bucket and prefix are server configuration.

A result update must compare all of:
- document ID;
- expected status SCANNING;
- exact S3 version ID;
- exact scan_attempt_id.

A result with any mismatch updates zero rows. Duplicate or delayed results must not overwrite a later attempt. The attempt ID must be regenerated on every retry/re-scan.

## Proposed outbox record

Use a transactional outbox row created in the same database transaction that moves a completed upload to PENDING_SCAN. Suggested fields:

| Column | Proposed type | Purpose |
|---|---|---|
| id | bigint identity | Primary key |
| event_id | uuid | Unique immutable event id |
| aggregate_type | varchar(40) | DOCUMENT |
| aggregate_id | bigint | Project document ID |
| event_type | varchar(80) | DOCUMENT_SCAN_REQUESTED |
| payload | jsonb | Schema version, document ID, object key, S3 version ID |
| status | varchar(20) | PENDING / DISPATCHED / RETRY / DEAD |
| attempt_count | integer | Bounded dispatch attempts |
| next_attempt_at | timestamptz | Retry schedule |
| created_at | timestamptz | Creation time |
| dispatched_at | timestamptz | Successful send time |
| last_error_code | varchar(80) | Sanitized failure category |

Constraints and indexes to review:
- unique constraint on event_id;
- index for due PENDING/RETRY rows ordered by next_attempt_at and id;
- check constraints for status and non-negative attempt_count;
- payload must not contain presigned URLs, credentials, customer secrets, or file bytes.

## PostgreSQL concurrency approach

The outbox publisher should claim a small batch inside a short transaction using row-level locking (for example, FOR UPDATE SKIP LOCKED), then publish outside the transaction. Mark a row DISPATCHED only after SQS accepts the message. A crash after send but before marking dispatch can produce duplicate delivery; consumers must therefore be idempotent.

The scan-result consumer should use a conditional UPDATE, not a read-then-write sequence. It should include document ID, status, S3 version ID, and scan_attempt_id in the WHERE clause. Check that exactly one row changed before acknowledging the result. If zero rows changed, record a bounded stale/duplicate metric and acknowledge only after confirming the message is permanently stale, not transiently malformed.

## Migration and rollout sequence

1. Obtain a sanitized schema-only description from the actual staging PostgreSQL instance, including server major version, existing table definitions, constraints, indexes, and migration history.
2. Confirm the current Hibernate-generated schema and naming strategy against staging; entity annotations alone are not evidence of deployed schema.
3. Review whether S3 bucket versioning is enabled in the actual staging bucket and verify newly uploaded objects return non-null version IDs.
4. Prepare a reviewed Flyway baseline and additive migration in a separate change. Test against a disposable PostgreSQL instance of the same major version.
5. Add nullable columns first. Backfill no legacy row to CLEAN. Leave legacy version IDs null unless an operator-approved process can prove the exact stored object version.
6. Deploy application compatibility code, verify reads/writes, then plan constraints for new rows only. Avoid a NOT NULL constraint until legacy handling is explicitly resolved.
7. Implement the outbox, publisher, scanner worker, and result consumer as separate reviewable changes.
8. Run migration, concurrency, duplicate-delivery, overwrite, timeout, restore, and download-authorization tests in staging.
9. Keep S3 disabled and do not apply Terraform or deploy production until the release owner explicitly approves.

## Required acceptance tests

- Completion rejects or safely holds an upload when S3 returns no version ID.
- A later PUT to the same key cannot change the version scanned for the earlier document.
- Worker claims assign a fresh attempt ID atomically.
- A delayed result from attempt A cannot classify attempt B.
- A result for another version cannot change document status.
- Duplicate outbox publication and duplicate SQS delivery are harmless.
- Scanner timeout/unavailable/error always remains non-CLEAN.
- Only CLEAN documents can be listed or downloaded.
- PostgreSQL migration succeeds on a representative sanitized staging schema and backup restore is rehearsed.

## Explicit non-goals

This draft does not add Flyway, alter JPA entities, create database tables, query any database, enable S3, create AWS resources, or deploy code. It is a schema review artifact only.
