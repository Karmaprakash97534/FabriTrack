# FabriTrack Manufacturing ERP — Production Readiness Checklist

This document is an operational checklist. It does not mean production deployment or a database backup has been performed.

## Current deployment boundary
- ERP development work is maintained on `feature/manufacturing-erp-foundation`.
- Do not merge or deploy this branch without an explicit release approval.
- Never point local or test jobs at the live Render database.
- Keep existing customer, enquiry, and order records intact.

## Database safety before release
1. Confirm the Render PostgreSQL service and database name from the deployment owner; do not copy credentials into Git.
2. Take a provider-managed PostgreSQL backup/snapshot before any schema or application release.
3. Record the backup timestamp and verify that the backup is restorable in a separate non-production database.
4. Review Hibernate schema changes against the existing production schema. The current `spring.jpa.hibernate.ddl-auto=update` setting is not a substitute for versioned migrations.
5. Introduce and test versioned Flyway/Liquibase migrations in a separate change before switching production schema management.
6. Test upgrade from a copy of the current production schema and data; verify row counts and key relationships.
7. Define a rollback plan for both application version and database changes. A database restore may lose writes made after the snapshot.

## Access control review
- Current security configuration protects `/erp.html`, `/erp.js`, and `/api/**` with `ROLE_ADMIN`.
- Do not expose ERP APIs to anonymous users or customer accounts.
- Before adding Manager, Accountant, Storekeeper, or Worker roles, define a permission matrix per endpoint and test both allowed and denied access.
- Keep admin credentials in Render environment variables; never commit secrets.
- Retain CSRF protection for browser-based state-changing requests.

## ERP staff roles (feature branch)
The application supports optional in-memory staff accounts configured through Render environment variables. The admin account remains mandatory.

| Role | Environment variables | Intended permissions |
|---|---|---|
| Storekeeper | `STOREKEEPER_USERNAME`, `STOREKEEPER_PASSWORD` | Material and supplier reads, stock movements, purchase orders and goods receiving/cancellation. No supplier payments or financial ledgers. |
| Production Manager | `PRODUCTION_MANAGER_USERNAME`, `PRODUCTION_MANAGER_PASSWORD` | BOM/MRP, production orders, material issues, cutting, attendance, QC, finished goods and dispatch. |
| Accountant | `ACCOUNTANT_USERNAME`, `ACCOUNTANT_PASSWORD` | Invoices, invoice payments, expenses, expense payments, ledgers, cash book, supplier payments, and read-only dispatch/finished-goods reconciliation. |

- Each optional role must be configured with both username and password, or neither; usernames must be unique.
- Credentials are encoded with BCrypt in the in-memory user store and must be supplied as deployment secrets/environment variables, never committed.
- `/erp.html` and `/erp.js` are accessible to configured staff roles; the separate admin pages remain admin-only.
- Unmatched ERP endpoints remain admin-only by default.
- These roles are coarse endpoint-level access controls, not a complete per-record/branch permission system. Accounts are in-memory and will need a persistent user/role store, audit trail, account lifecycle controls, and dedicated authorization tests before broad commercial rollout.
- Do not add these environment variables to the live Render service until the release is approved and each role's access is tested.

## Release verification
- Run backend unit/integration tests and frontend production build.
- Test login/logout, CSRF rejection, and unauthenticated/unauthorized API responses.
- Test material receipts/issues, purchase receiving, production consumption, QC, finished goods, dispatch, invoices, payments, and ledgers against a disposable database.
- Reconcile stock: opening + receipts - issues/dispatches = expected balance.
- Reconcile invoices: taxable + GST = total; paid + outstanding = total.
- Verify invoice print output and CSV exports with representative data.
- Confirm no secrets, personal customer data, or production database dumps are present in build artifacts or logs.

## Known limitations to resolve before statutory or commercial use
- Invoice print view is a printable record, not a complete statutory GST invoice. Seller/buyer GSTIN, HSN/SAC, place of supply, addresses, invoice numbering policy, and other applicable fields require business/CA review.
- CSV exports are operational reports, not audited financial statements.
- Current ERP access is admin-only; granular roles are not yet implemented.
- Backup, restore, migration, and production end-to-end exercises have not been executed by this code change.
