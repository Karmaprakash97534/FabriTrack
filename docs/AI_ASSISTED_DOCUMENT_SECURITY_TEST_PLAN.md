# AI-Assisted Document Security Test Plan

## Purpose

This plan converts the current document upload and malware-scan security risks into
repeatable tests. It is a test-design artifact, not evidence that every scenario
has already been executed.

## Current automated baseline

The latest reviewed GitHub Actions run for commit `ff9dfec90989a4429ddcb6fa275c13a470a539cd`
reported 88 backend tests with 0 failures, 0 errors, and 0 skipped tests.
Frontend production build, backend build, and Terraform validation also passed.

Existing coverage includes scan state transitions, ClamAV INSTREAM protocol handling,
upload completion state checks, download restrictions for non-clean documents,
message validation, and repository compare-and-set behavior.

## Priority 0 — exact object identity

| ID | Scenario | Expected result | Execution status |
|---|---|---|---|
| DOC-VERSION-001 | Upload object version A, then overwrite the same key with version B before completion | Completion binds only the intended version; bytes from B must not be accepted as A | Blocked: VersionId binding not implemented |
| DOC-VERSION-002 | Scan version A, overwrite key with B, then request download | Download returns A only; never silently falls back to latest key version | Blocked: VersionId binding not implemented |
| DOC-VERSION-003 | Referenced noncurrent version is removed by lifecycle cleanup | Live document retention policy prevents deletion of a referenced version | Staging/retention validation required |
| DOC-IAM-001 | API runtime performs version-specific HeadObject/GetObject | Allowed only with explicitly scoped version-read permission | Staging IAM verification required |
| DOC-IAM-002 | API runtime attempts object deletion | Denied | Staging IAM verification required |

## Priority 1 — upload and ownership

| ID | Scenario | Expected result | Execution status |
|---|---|---|---|
| DOC-UPLOAD-001 | Complete an upload twice | Idempotent response; no duplicate scan claim | Existing automated coverage |
| DOC-UPLOAD-002 | Complete upload with missing object | Request rejected; document does not become CLEAN | Verify/extend automated test |
| DOC-UPLOAD-003 | Complete upload with wrong content length or metadata | Request rejected; document remains untrusted | Verify/extend automated test |
| DOC-UPLOAD-004 | Client uploads more than the requested 10 MB through the presigned PUT URL | Storage rejects the oversized body before accepting it; completion-side validation remains defense in depth | Open security gap: current PUT flow checks size only after upload |

| DOC-AUTH-001 | Customer requests another customer's document | No document metadata or download URL is disclosed | Verify/extend automated test |
| DOC-AUTH-002 | Customer requests document from another project | Request denied | Verify/extend automated test |

## Priority 1 — scanner and state machine

| ID | Scenario | Expected result | Execution status |
|---|---|---|---|
| DOC-SCAN-001 | Scanner reports FOUND | Document becomes INFECTED; download denied | Existing automated coverage |
| DOC-SCAN-002 | Scanner returns malformed or unknown response | Fail closed; never mark CLEAN | Existing automated coverage |
| DOC-SCAN-003 | Scanner times out or connection fails | SCAN_FAILED or safe retry path; never CLEAN | Existing automated coverage |
| DOC-SCAN-004 | Duplicate result for same scan attempt | Idempotent state handling; no stale transition | Verify/extend attempt-bound handling |
| DOC-SCAN-005 | Late result arrives after a newer scan attempt | Old result cannot overwrite newer attempt | Blocked: attempt binding not implemented |
| DOC-SCAN-006 | Result references wrong object version | Result rejected; document cannot become CLEAN | Blocked: version/attempt binding not implemented |

## Priority 2 — operations and resilience

| ID | Scenario | Expected result | Execution status |
|---|---|---|---|
| DOC-OPS-001 | Scanner queue unavailable | Upload remains untrusted; retry/recovery is observable | Not implemented end-to-end |
| DOC-OPS-002 | Worker crashes after claiming a job | Job is recoverable without duplicate unsafe transition | Worker not implemented |
| DOC-OPS-003 | Outbox publish fails after DB transaction | Event remains durable and can be republished | Outbox not implemented |
| DOC-OPS-004 | Logs contain upload or scanner errors | No credentials, presigned URLs, or customer document bytes are logged | Add log review/test |

## Release gates

1. Do not enable S3-backed scanning until exact VersionId is captured at upload
   completion and used for signature validation, scanner input, and downloads.
2. Bind scan results to an immutable scan-attempt ID and object VersionId.
3. Implement durable outbox, worker, authenticated result handling, retries,
   and idempotency before enabling asynchronous scanning.
4. Verify staging PostgreSQL schema and migration history before any migration.
5. Verify staging runtime IAM and S3 lifecycle retention with synthetic objects.
6. Run the full test suite and security regression suite against the release commit.
7. Keep production deployment, AWS changes, and database migrations behind
   explicit owner approval.

## Test reporting rule

Mark a scenario **Passed** only when an automated test or controlled staging
execution produces recorded evidence. A designed test case or code review is
not a passing test.
