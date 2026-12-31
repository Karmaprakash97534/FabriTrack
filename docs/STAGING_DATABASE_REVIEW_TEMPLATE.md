# Staging PostgreSQL Review Evidence Template

> Fill this using an approved read-only account against the actual staging database. Do not put passwords, connection strings, tokens, customer rows, personal data, or production information in this file or a GitHub issue. Share only sanitized schema metadata through an approved private channel. This template is not a migration approval.

## Environment facts

- [ ] Environment confirmed as staging (not production)
- [ ] Database owner / reviewer:
- [ ] PostgreSQL major version:
- [ ] Application release / commit inspected:
- [ ] Schema name(s) inspected:
- [ ] Read-only inspection performed on (date/time, timezone):
- [ ] Backup/restore owner and latest restore rehearsal reference:

## Existing document table

Record the actual staging definitions, not inferred JPA annotations.

| Item | Actual staging value |
|---|---|
| Table name | |
| Primary key name and type | |
| Customer/project ownership columns and types | |
| Object key column name/type/length/nullability | |
| Original filename column name/type/length/nullability | |
| Content type column name/type/length/nullability | |
| Expected size column name/type/nullability | |
| Existing verified / scan-status columns | |
| Created / verified timestamp columns and types | |
| Unique constraints | |
| Foreign keys | |
| Indexes | |
| Triggers / generated columns | |

Do not paste table rows or customer data. If sample values are needed to diagnose a schema issue, use synthetic values in a disposable database.

## Migration history

| Item | Actual staging value |
|---|---|
| Migration tool in use | |
| Migration history table | |
| Current baseline / latest version | |
| Applied migration count | |
| Pending migrations | |
| Existing manual schema changes known to owner | |

If no migration tool is currently used, state that explicitly and identify the approved baseline plan. Do not introduce Flyway baseline settings by guesswork.

## S3 staging facts

| Item | Actual staging value |
|---|---|
| Bucket identifier (redact account IDs if present) | |
| Bucket versioning state | |
| Encryption configuration | |
| Public access block verified | |
| Newly uploaded test object returns VersionId | |
| Test object version retrieval verified | |
| Lifecycle / retention policy reviewed | |

Never include presigned URLs, object contents, credentials, account secrets, or customer file names. Use a synthetic test object in a dedicated staging prefix.

## Compatibility review

- [ ] Current application can read existing rows.
- [ ] Existing rows with null scan status are treated as untrusted.
- [ ] Legacy verified=true is not mapped to CLEAN.
- [ ] New nullable columns can be added without breaking the currently deployed app.
- [ ] Application and database column naming strategy has been checked.
- [ ] PostgreSQL timestamp and UUID mappings have been tested.
- [ ] Index/constraint names do not conflict with existing objects.
- [ ] Migration tested on a disposable database matching staging PostgreSQL major version.
- [ ] Backup and restore rehearsal completed.
- [ ] Rollback / forward-fix plan reviewed.

## Required approvals before migration

| Approval | Name / reference | Date |
|---|---|---|
| Database owner confirms schema evidence | | |
| Backend reviewer approves migration SQL | | |
| Security reviewer approves legacy-row treatment | | |
| Release owner approves staging migration window | | |

## Decision

Choose one and explain:

- [ ] BLOCKED — evidence incomplete or incompatible
- [ ] READY FOR STAGING MIGRATION REVIEW — evidence complete; migration still requires separate approval
- [ ] REJECTED — include reason

Decision notes:

---

## Guardrails

- This template does not authorize production access, production migration, AWS changes, Terraform apply, merge, or deployment.
- Do not commit raw schema dumps if they expose internal identifiers or sensitive metadata. Prefer sanitized table/column/constraint summaries.
- Never share credentials or secrets with ChatGPT or in repository content.
- No Flyway migration should be authored against assumed schema. No migration should be run until the database owner and release owner approve it.
