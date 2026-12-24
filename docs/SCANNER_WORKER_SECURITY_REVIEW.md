# Document Scanner Worker Security Review

> Review checklist only. No worker, queue consumer, S3 access, or deployment is implemented by this document.

## Current verified boundary

- Document scan states and conditional status transitions exist in the application branch.
- ClamAV INSTREAM client exists behind a disabled-by-default property.
- A dedicated SQS queue and DLQ are defined in Terraform.
- There is no transactional outbox publisher, SQS consumer, scanner worker, or authenticated result consumer yet.
- The document entity does not yet persist an S3 VersionId or scan-attempt UUID.
- Actual staging database schema and actual staging bucket versioning have not been verified.
- S3 document feature remains disabled by default.

## Required trust boundaries

| Boundary | Required control | Reject / fail behavior |
|---|---|---|
| Upload completion -> database | Persist exact S3 VersionId from server-side S3 response | Missing version: do not queue as scannable |
| Database -> outbox | Commit status and outbox event atomically | Transaction rollback leaves neither partial change |
| Outbox -> SQS | Send only minimal schema-versioned message | Bounded retry; never mark dispatched before SQS accepts |
| SQS -> worker | Validate schema, event ID, document ID, object key shape, version ID | Reject malformed/unknown messages; DLQ after bounded receives |
| Worker -> S3 | Fixed configured bucket/prefix; exact VersionId; least-privilege GetObjectVersion | No arbitrary bucket, URL, key traversal, or latest-version fallback |
| Worker -> ClamAV | Bounded file bytes, time, CPU, memory, temp storage; maintained signatures | Timeout/unavailable/error is not CLEAN |
| Result -> database | Authenticated internal channel and CAS on document, version, attempt ID, SCANNING | Stale/duplicate/mismatched result changes zero rows |
| Database -> customer download | Only CLEAN and correct customer/project ownership | Every other state denied |

## Worker processing contract

1. Receive one SQS message with schema version, event ID, document ID, object key, S3 VersionId, and creation timestamp.
2. Validate every field, enforce maximum message size, and reject unsupported schema versions.
3. Load the document from the database and verify its object key and S3 VersionId match the message.
4. Atomically claim PENDING_SCAN -> SCANNING and create a fresh scan_attempt_id. If the claim fails, determine whether the message is stale/duplicate; do not scan a different version.
5. Fetch only the exact S3 object version from a server-configured bucket and permitted prefix.
6. Stream to the scanner with strict byte and time limits. Do not persist uploaded bytes beyond bounded temporary storage.
7. Record engine and signature database versions plus scan timestamp.
8. Submit a result bound to document ID, object key, S3 VersionId, and scan_attempt_id through an authenticated internal result path.
9. Acknowledge SQS only after durable result handling or confirmed permanent staleness. Retry transient failures; allow bounded redrive to DLQ.
10. Emit metrics for queue age, scan duration, verdict counts, failure codes, retries, DLQ depth, and stale results. Never log document contents, presigned URLs, credentials, or customer personal data.

## Infrastructure review requirements

- Worker runs in a private network and exposes no public HTTP endpoint.
- Workload identity / IAM role only; no static AWS credentials.
- Read permission limited to the exact private bucket and upload prefix, including version reads.
- Queue consumer permission limited to the dedicated scan queue and its DLQ operations as required.
- No S3 PutObject or DeleteObject permission for the scanner worker.
- API publisher role is send-only; it cannot consume messages.
- Queue encryption, TLS, visibility timeout, retention, redrive, and alarms reviewed.
- Scanner engine and signature updates are authenticated, monitored, and pinned to approved release channels.
- Resource limits and temporary storage isolation are tested under maximum allowed upload size.

## Failure-injection test matrix

| Scenario | Expected outcome |
|---|---|
| SQS duplicate delivery | At most one active attempt; duplicate is harmless |
| Same key, newer S3 version | Worker reads only the version recorded for the document |
| Missing VersionId | No scan; never CLEAN |
| Delayed result from old attempt | Conditional update affects zero rows |
| Wrong document ID or object key | Reject; no state change |
| ClamAV unavailable / timeout | SCAN_FAILED or bounded retry; never CLEAN |
| ClamAV malformed response | SCAN_FAILED; never CLEAN |
| File exceeds configured limit | Reject safely; never CLEAN |
| Worker crashes before result | Message retried; claim lease/recovery policy prevents permanent stuck state |
| Worker crashes after result before SQS ack | Duplicate result is idempotent |
| Database unavailable | Do not acknowledge result as successful |
| DLQ threshold reached | Alert operator; no automatic CLEAN or silent drop |

## Operational recovery

- Define a bounded SCANNING lease/claim timeout and a recovery process that requeues only the same exact object version with a new scan_attempt_id.
- Replays must retain original event IDs for audit and create a new attempt ID for each actual scan.
- DLQ redrive requires operator review and must not bypass document/version/attempt validation.
- A scanner signature database outage or stale signatures must stop clean classification according to the security policy.
- Maintain a runbook for queue pause, worker isolation, retry, DLQ inspection, and incident evidence preservation.

## Release gates

- [ ] Actual staging PostgreSQL schema reviewed and migration approved.
- [ ] S3 bucket versioning verified in staging; newly uploaded test object returns VersionId.
- [ ] VersionId and scan_attempt_id persisted by reviewed migration.
- [ ] Outbox transaction and publisher implemented and tested.
- [ ] Worker and authenticated result consumer implemented.
- [ ] IAM policies reviewed against deployed role identities.
- [ ] PostgreSQL integration tests, SQS contract tests, and scanner failure-injection tests pass.
- [ ] Only CLEAN documents are downloadable.
- [ ] Backup/restore and rollback rehearsed.
- [ ] Security and release owners approve staging rollout.

## Explicit non-goals

This review does not create migrations, add a worker, connect to SQS/S3/ClamAV, apply Terraform, enable S3, merge the draft PR, or deploy any environment.


## Additional implementation finding: scanner socket timeout is not a total scan deadline

The current ClamAV adapter applies a connect timeout and Java socket read timeout.
The read timeout bounds waiting for the scanner's reply, but it does not impose a
total wall-clock deadline on the complete scan and does not bound blocking socket
writes while streaming chunks to the daemon. A stalled or overloaded scanner
connection could therefore hold a worker thread longer than the intended scan
budget. The current adapter is also an in-process client, not an isolated worker;
its presence does not provide worker-level CPU, memory, or temporary-disk limits.

Before connecting this adapter to queue consumption:
- Add a worker-enforced end-to-end deadline covering S3 read, stream transfer,
  ClamAV processing, result persistence, and message acknowledgement.
- Ensure a timeout cancels/closes the underlying S3 and socket streams and releases
  temporary resources; do not rely only on interrupting a future if the I/O call
  is not interruptible.
- Bound concurrent scans and queue prefetch so a slow scanner cannot exhaust
  threads, sockets, or memory.
- Set the SQS visibility/extension policy from the measured maximum processing
  deadline plus result-persistence margin; keep the redrive policy bounded.
- Test a daemon that accepts a connection but stops reading, a daemon that reads
  the full stream but never replies, and a slow S3 source. Assert each attempt
  terminates within the configured deadline, releases resources, and never
  produces CLEAN.

The current scanner tests cover connect/read failures and protocol bounds, but
they do not establish an end-to-end worker deadline or cancellation behavior.
No worker, queue consumer, timeout implementation, or runtime setting was
changed by this review.
