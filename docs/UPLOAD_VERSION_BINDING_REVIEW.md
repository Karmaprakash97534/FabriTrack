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

### 5. Upload completion now uses a conditional state claim

The controller now performs the S3 metadata and signature checks, then calls
`updateScanStatusIfCurrent(id, PENDING_UPLOAD, PENDING_SCAN)`. Only the request
that updates one row returns the newly claimed `PENDING_SCAN` state. If the
conditional update affects zero rows, the controller reloads the row and returns
its already-advanced state only when that state is recognized as processed;
otherwise it returns a conflict. It no longer saves the stale entity after the
S3 checks.

A controller regression test covers the losing side of a concurrent completion:
the conditional update returns zero, the reloaded winning row is
`PENDING_SCAN`, and the stale entity is not saved. At the latest checked PR
head, GitHub checks passed for backend tests, frontend production build,
Terraform format/validate, and build.

Remaining limitations:
- The conditional claim and a future outbox insert are not yet one transaction,
  because the outbox table and publisher have not been implemented.
- The test is a controller-level race simulation, not a multi-transaction
  PostgreSQL concurrency test.
- Duplicate outbox publication still needs consumer-side idempotency using event
  and scan-attempt identity, not merely document ID.

Next regression gates:
- The repository `@DataJpaTest` already verifies two sequential conditional
  claims against the same row: the first updates one row and the second updates
  zero rows. This is a database-backed compare-and-set regression test, but it
  is not a simultaneous multi-transaction race test against PostgreSQL.
- When the approved PostgreSQL test environment is available, add a true
  concurrent-transaction test to verify that only one claim wins under contention.
- Once the outbox exists, prove that the claim and event insert are atomic and
  that at most one event is created.
- Prove stale completion cannot overwrite later states such as `SCANNING`,
  `CLEAN`, `INFECTED`, or `EXPIRED`.


### 6. Download URLs are not pinned to the scanned object version

The current `createDownloadUrl` builds its `GetObjectRequest` with only the
bucket and object key. It does not include an S3 VersionId because the document
row does not persist one. If a still-valid presigned PUT URL overwrites that key
after a clean verdict, a later download URL can resolve to the newer current
object rather than the exact bytes that were scanned.

This means the download path is not yet version-bound, even though it correctly
requires the database state to be `CLEAN`. Once version binding is implemented,
download URL creation must include the persisted, scanner-approved VersionId.
It must fail closed if that VersionId is missing; it must never silently fall
back to the latest object version.

Add this as a release gate: test that a clean document's download request
contains its exact persisted VersionId, and test that a missing VersionId cannot
produce a download URL.

### 7. Noncurrent S3 version retention must match document retention

The current Terraform lifecycle configuration expires noncurrent object versions
after 90 days. Once the application stores and uses an exact S3 VersionId, this
lifecycle rule can still remove a previously scanned version while the database
continues to reference it. A later download pinned to that version would then
fail, even though the document remains marked CLEAN.

Before enabling version-bound scanning, the storage owner must decide the
document-retention policy and make S3 version retention consistent with it.
Options include retaining noncurrent versions for at least the full permitted
document lifetime, or implementing a reviewed cleanup process that deletes a
version only after the corresponding document is expired/deleted and retention
requirements are satisfied. Do not simply increase or remove the lifecycle
expiration in production without an approved retention and cost review.

Regression gate: create two versions of a synthetic object, bind a test document
to the first version, overwrite the key, and verify that the first version
remains readable for the entire supported document-retention period. Also verify
that cleanup cannot remove a version still referenced by a live CLEAN document.
### 8. Runtime IAM must authorize exact-version API operations

The current runtime IAM policy grants `s3:GetObject` and `s3:PutObject`, while
the separate scanner-worker policy grants `s3:GetObjectVersion`. When the API
is changed to validate uploads against a captured VersionId and create
VersionId-pinned download URLs, those version-specific operations must be
authorized for the API runtime role as well.

For S3 version-specific reads, including `GetObject` requests that include a
`versionId` and version-specific `HeadObject`, the required object permission
is `s3:GetObjectVersion`. The current runtime policy does not include it.
Without an approved policy update, version-pinned signature validation or
download URL access may fail with AccessDenied even if the scanner worker can
read the version.

Keep permissions separated by responsibility: grant the API runtime role only
the version-specific read access it needs, retain the worker's read-only
version access, and do not grant either role object deletion. Confirm the
actual role attachments and bucket policy in staging before rollout; this
repository's policy document alone does not prove which role is attached to
the deployed service.

Regression gate: use the staging runtime identity to perform a version-specific
HeadObject/GetObject against a synthetic object and generate a version-pinned
presigned download URL. Verify the exact version can be fetched and that an
unversioned fallback is not used. Do not apply IAM changes to AWS as part of
this code review.

### 9. Upload size is enforced after S3 accepts the PUT

The API validates the requested size before issuing a URL and checks the stored
Content-Length during completion. However, the current presigned PUT request
contains no explicit S3-enforced content-length range or POST policy. Therefore,
the 10 MB application check happens after the object has already been uploaded.
A caller holding a valid URL may consume more storage and bandwidth with an
oversized PUT; completion will reject the object, but that is not an upload-time
resource limit.

Treat this as an upload-abuse release blocker before exposing this endpoint to
untrusted users. Evaluate an upload mechanism that enforces a content-length
range at S3 acceptance (for example, a presigned POST policy with a
content-length-range condition), or another server-verified upload gateway with
strict streaming limits. Do not assume a browser-supplied Content-Length header
is enforceable or trustworthy. Add tests proving S3 rejects an oversized upload
before it is stored, and retain the completion-side size check as defense in depth.
No AWS or runtime behavior was changed by this review.


### 10. CORS origins must be environment-specific

The Terraform default for `documents_cors_allowed_origins` includes the hosted
application origin plus localhost development origins. CORS is not an
authorization boundary and does not replace session ownership checks or
short-lived presigned URLs, but unnecessary development origins should not be
carried into staging or production configuration. Supply an explicit,
reviewed origin list for each deployed environment; staging/production should
contain only the exact HTTPS frontend origins that need browser access. Do not
use wildcard origins. Keep localhost entries limited to local development.

Release check: inspect the rendered Terraform plan and deployed bucket CORS
configuration for each environment; confirm no wildcard or localhost origin is
present in staging/production and that required browser flows still work.
No bucket configuration was changed by this review.


### 11. Abandoned uploads have no verified expiry/cleanup workflow

The upload flow creates a `PENDING_UPLOAD` database row before returning a
five-minute presigned PUT URL. Expiry of that URL only prevents future use of
the URL; it does not expire the database row or remove an object that may
already have been uploaded. The state machine permits
`PENDING_UPLOAD -> EXPIRED`, but this review has not found a scheduled
reconciliation/cleanup worker that performs that transition for abandoned
uploads.

Without a bounded cleanup workflow, abandoned rows can accumulate, and
partially completed uploads or uploaded objects rejected during completion can
remain in private storage indefinitely. Do not add a blind age-based S3 delete:
a cleanup process must re-check ownership/state and must not delete an object
that has advanced into scanning or another live state.

Before release, implement a bounded reconciliation job with a documented
grace period longer than the presigned URL lifetime. It should conditionally
transition only stale `PENDING_UPLOAD` rows to `EXPIRED`, verify that no
active scan/outbox event references the object, and delete only the exact
unreferenced S3 object version once version binding and retention rules are
approved. Record cleanup outcomes and retry transient failures safely.

Regression gates:
- An upload URL that expires without a PUT eventually moves its row from
  `PENDING_UPLOAD` to `EXPIRED`.
- A successful upload awaiting completion is not expired before the grace
  period; completion racing with cleanup has exactly one conditional winner.
- A row already in `PENDING_SCAN`, `SCANNING`, or `CLEAN` is never selected
  for abandoned-upload cleanup.
- Cleanup failure is observable and retryable; it never deletes a version
  referenced by a live document.
- Until exact-version cleanup is implemented and tested, do not automatically
  delete S3 objects from this path.

No scheduler, database migration, S3 deletion, or runtime behavior was changed
by this review.


## 12. Completion-time metadata/signature time-of-check race

The current completion path performs an unversioned S3 HeadObject request to
validate stored size and Content-Type, then performs a separate unversioned ranged
GetObject request to validate the file signature. A still-valid presigned PUT
URL can potentially be reused to overwrite the same key between those requests.
The metadata check and signature check could therefore observe different object
bytes. The current code does not persist an S3 VersionId, so it cannot prove that
both checks, a later malware scan, and a customer download refer to one immutable
object version.

Required remediation before enabling document uploads in a production environment:
- Require bucket versioning and reject a missing/null VersionId from the completion
  metadata response.
- Capture the VersionId from the server-side completion response and issue the
  signature-range GetObject against that exact VersionId, never the latest key.
- Persist the VersionId atomically with the PENDING_UPLOAD -> PENDING_SCAN claim
  and the future outbox event; do not queue a document if that binding fails.
- Ensure subsequent scanner reads and customer download URLs are also pinned to
  the persisted VersionId.
- Add a regression test that simulates an overwrite between metadata and signature
  reads and verifies that the second read is pinned to the first response's
  VersionId. Also test missing VersionId and mismatched-version rejection.

This is a code-review finding, not a claim that an exploit has occurred. No
controller behavior, S3 configuration, IAM policy, or production resource was
changed by recording it.
