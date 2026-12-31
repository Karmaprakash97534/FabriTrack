# PostgreSQL Migration Preflight (Read-Only)

## Purpose

Use this checklist before introducing Flyway migrations or an outbox table. The repository's H2 tests do not establish the shape of the deployed PostgreSQL schema. Run these checks against a staging database that represents the deployed application version. Do not paste connection strings, passwords, customer rows, or a production dump into GitHub.

## 1. Record database version

Run in a read-only SQL session:

```sql
SELECT version();
SHOW server_version;
```

Record the PostgreSQL version and environment name in the release ticket (not credentials or host secrets).

## 2. Inspect the document table and columns

```sql
SELECT table_schema, table_name
FROM information_schema.tables
WHERE table_type = 'BASE TABLE'
  AND table_name = 'project_documents'
ORDER BY table_schema;

SELECT table_schema, column_name, data_type, udt_name,
       is_nullable, column_default, character_maximum_length
FROM information_schema.columns
WHERE table_name = 'project_documents'
ORDER BY table_schema, ordinal_position;
```

Confirm the actual schema, column names/types/nullability/defaults, and whether scan_status already exists. Do not assume Java field names map to a guessed deployed schema.

## 3. Inspect constraints and indexes

```sql
SELECT tc.table_schema, tc.constraint_name, tc.constraint_type,
       kcu.column_name, ccu.table_name AS referenced_table,
       ccu.column_name AS referenced_column
FROM information_schema.table_constraints tc
LEFT JOIN information_schema.key_column_usage kcu
  ON tc.constraint_schema = kcu.constraint_schema
 AND tc.constraint_name = kcu.constraint_name
LEFT JOIN information_schema.constraint_column_usage ccu
  ON tc.constraint_schema = ccu.constraint_schema
 AND tc.constraint_name = ccu.constraint_name
WHERE tc.table_name = 'project_documents'
ORDER BY tc.table_schema, tc.constraint_name, kcu.ordinal_position;

SELECT schemaname, tablename, indexname, indexdef
FROM pg_indexes
WHERE tablename = 'project_documents'
ORDER BY schemaname, indexname;
```

Review primary keys, foreign keys, unique constraints, and existing indexes before writing migration DDL.

## 4. Check migration history and table ownership

```sql
SELECT table_schema, table_name
FROM information_schema.tables
WHERE table_name ILIKE '%flyway%'
   OR table_name ILIKE '%liquibase%'
ORDER BY table_schema, table_name;

SELECT table_schema, table_name
FROM information_schema.tables
WHERE table_schema NOT IN ('pg_catalog', 'information_schema')
ORDER BY table_schema, table_name;
```

If a migration history table exists, inspect its schema and migration records with the database owner. Do not create a new Flyway baseline until existing migration ownership/history is understood.

## 5. Capture a schema-only artifact securely

A database operator may create a schema-only dump using their approved secret manager and connection method, for example:

```sh
pg_dump --schema-only --no-owner --no-privileges "$STAGING_DATABASE_URL" > staging-schema.sql
```

The environment variable is a placeholder for the operator's locally managed connection string. Never put its value in shell history, logs, issue comments, or this repository. Review the dump for sensitive comments/identifiers and share only through the approved private review channel. Do not commit it.

## 6. Migration approval gates

Before a migration PR is approved, attach evidence (without secrets or customer data) that:

- the staging schema matches the target deployment version;
- the migration was tested against the same PostgreSQL major version on a disposable database;
- existing document rows and the legacy verified flag have a reviewed, conservative backfill plan;
- legacy rows are not marked CLEAN without a successful malware scan;
- migration locking, duration, rollback/forward-repair, and backup/restore have been rehearsed;
- application startup with Hibernate validate succeeds after migration;
- production rollout has a separately reviewed maintenance/rollback plan and explicit approval.

## Current status

This file is a read-only operator checklist. No database has been queried, no migration has been applied, and no production or AWS resource has been changed by adding it.