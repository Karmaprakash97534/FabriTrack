# S3 Upload Version Binding Review

## Scope

Read-only review of the current customer document upload-completion flow on
`feat/document-scan-state-model`. This document records findings and a safe
implementation sequence. It does not change runtime behavior or database schema.

## Current flow observed

1. `createUploadUrl` creates a unique object key and saves a
   `ProjectDocument` row in `PENDING_UPLOAD`.
2. The API returns a presigned PUT URL with a five-minute expiry.
3. `completeUpload` calls `HeadObject` using only bucket and object key.
4. The API checks content length, content type, and a file signature.
5. It changes the row to `PENDING_SCAN`.
6. The current entity has no S3 VersionId field.
7. The signature read uses `GetObject` with bucket and key, not a specific version.

## Findings / risks

### 1. Exact uploaded object version is not bound to the database row

The S3 `HeadObjectResponse` is available, but the controller does not read or
persist its `versionId()`. The later queue-message contract requires a nonblank
S3 VersionId, so the current upload path cannot yet create a trustworthy
version-bound scan job.

### 2. Validation reads the current key, not a pinned version

The signature check uses `GetObject` with only bucket and key. If the object key
is overwritten between completion validation and later scanning, a worker that
reads the key without a pinned VersionId could scan different bytes from those
originally validated. The worker must never fall back to the latest version.

### 3. Presigned PUT URLs are reusable until expiry

A five-minute presigned PUT URL may be used more than once while valid. A unique
key reduces collisions but does not itself bind the row to one immutable upload
version. Bucket versioning and explicit VersionId capture are required for the
proposed exact-version workflow.

### 4. Hibernate schema auto-update is enabled

`spring.jpa.hibernate.ddl-auto=update` is configured. Adding a JPA field before
a reviewed database migration strategy is established could cause schema changes
during application startup. Do not add a VersionId or attempt/lease columns to the
entity until the actual staging schema and migration ownership are verified and
the migration approach is approved.

## Required implementation sequence

1. Obtain sanitized, read-only evidence of the actual staging PostgreSQL schema
   and migration history using the existing preflight checklist.
2. Verify S3 bucket versioning in staging using a synthetic test object; confirm
   that upload and `HeadObject` return a VersionId and that exact-version reads work.
3. Agree on the database migration tool/baseline and add nullable columns for
   the exact S3 VersionId and scan-attempt identity through a reviewed migration.
4. Change completion to capture the server-returned VersionId and persist it
   before moving to a queueable state.
5. Perform signature validation against that exact VersionId, not the latest key.
6. Insert an outbox event in the same database transaction as the state change.
7. Publish the outbox event with bounded retries; mark it dispatched only after
   SQS accepts the message.
8. Require the worker to verify document ID, object key, VersionId, and attempt
   identity before scanning and before recording a verdict.
9. Keep downloads restricted to `CLEAN`; every scanner error or mismatch fails closed.

## Release blockers

- Actual staging schema and migration baseline are not verified in this review.
- S3 versioning and exact-version retrieval have not been verified against staging.
- No VersionId/attempt columns, transactional outbox, publisher, worker, or result
  consumer are implemented by this review.
- No database migration, AWS change, merge, or deployment was performed.

## Security invariant

A document may become `CLEAN` only after a trusted scanner has scanned the exact
S3 object version bound to that document and the result has been accepted through
an authenticated, attempt-bound, conditional state transition.

## Additional concurrency finding

### 5. Upload completion is not claimed with a conditional database transition

The current method reads a `PENDING_UPLOAD` entity, performs S3 checks, then
sets `PENDING_SCAN` and calls `save`. The early return makes sequential repeated
completion idempotent, but two concurrent requests can both read
`PENDING_UPLOAD`, both validate the same key, and both attempt to persist the
transition. Once an outbox publisher exists, this pattern could create duplicate
scan events unless the state transition and outbox insertion are protected by a
single transaction and a conditional update / unique event constraint.

Required regression coverage:
- Two completion requests racing for the same document must produce exactly one
  successful state claim and at most one outbox event.
- A stale completion must not overwrite a later state such as `SCANNING`,
  `CLEAN`, `INFECTED`, or `EXPIRED`.
- Duplicate outbox publication must be harmless at the consumer using event and
  scan-attempt identity, not merely document ID.

This is a design finding only; no concurrency behavior was changed in this review.
