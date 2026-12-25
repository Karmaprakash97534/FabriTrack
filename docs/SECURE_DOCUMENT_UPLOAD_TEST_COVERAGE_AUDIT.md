# Secure Document Upload Test Coverage Audit

**Scope:** Static review of the test files present in PR #61 (`feat/document-scan-state-model`) against the security QA plan in this PR.

**Evidence boundary:** This is a source-level coverage inventory. It does not claim that tests were executed in this review. The latest workflow snapshot checked for PR #61 showed Backend build, FabriTrack CI, and AWS Infrastructure Validation as successful.

## Existing automated test coverage found

| Area | Existing test file | Coverage visible in source |
|---|---|---|
| Scan state transitions | `DocumentScanStateMachineTest` | Allowed forward transitions; rejects skipped, terminal, null, and no-op transitions |
| Scan result persistence | `DocumentScanResultServiceTest` | Claim, CLEAN/INFECTED verdicts, stale result rejection, scanner failure, invalid IDs/verdict |
| ClamAV protocol | `ClamAvInstreamScannerTest` | Explicit clean/infected replies, unknown/malformed replies, reply limits, size mismatch, timeout, connection failure, zero-read stream |
| Scan message validation | `ScanJobMessageTest` | Schema version, event/document identity, object key traversal/control characters, required S3 VersionId and timestamp |
| Database compare-and-set | `ProjectDocumentScanStatusRepositoryTest` | Sequential conditional claim succeeds once and rejects a repeated claim |
| Upload API | `CustomerDocumentControllerTest` | Upload metadata/signature checks, state transition, duplicate/concurrent completion behavior, and download/list restrictions (see test source for exact cases) |

## Important gaps that remain release blockers

1. **No persisted S3 VersionId on the document row.** Message validation alone does not prove the upload, scan, verdict, and download all refer to the same immutable object version.
2. **No scan-attempt identity/lease on the document row.** The current result service conditionally updates by document ID and status only. It is not safe to accept an externally delivered verdict as a production result boundary.
3. **No transactional outbox or publisher integration test.** There is no proof that the state claim and outbox event are committed atomically or that retries are idempotent.
4. **No end-to-end worker/result consumer.** The ClamAV adapter is isolated and is not evidence of a complete queue-to-database scan workflow.
5. **No PostgreSQL concurrent-transaction contention test.** The repository test is sequential and does not prove behavior under simultaneous transactions against the deployed database engine.
6. **No staging S3 integration evidence.** Versioning, exact-version HEAD/GET, version-pinned downloads, IAM permissions, CORS, and oversized-upload rejection have not been verified against an AWS staging bucket.
7. **No retention lifecycle proof.** A referenced object version must remain available for the full supported document-retention period.

## Recommended order of work

1. Obtain sanitized, read-only staging schema and migration-history evidence; confirm migration ownership before changing entities.
2. Verify S3 versioning and exact-version reads using synthetic objects in staging.
3. Design and review nullable document VersionId and scan-attempt/lease columns with an explicit migration.
4. Bind upload completion, signature validation, scan job, scanner read, accepted verdict, and download URL to the same VersionId.
5. Implement transactional outbox + idempotent publisher/consumer, with attempt-bound conditional result acceptance.
6. Add PostgreSQL concurrency and AWS staging integration tests; attach run evidence to the release review.

## Release decision

**Do not enable the document-scanning feature or merge/deploy the scan workflow yet.** Existing unit/repository/controller tests are useful foundations, but they do not close the version-binding, attempt-binding, outbox, worker, staging-IAM, or retention gaps. No database, AWS, production, or deployment changes were made by this audit.
