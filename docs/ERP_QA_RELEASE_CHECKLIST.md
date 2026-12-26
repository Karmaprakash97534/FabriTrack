# FabriTrack ERP — QA and release-readiness checklist

This checklist is the working acceptance plan for the manufacturing ERP feature branch. A checked item means evidence has been recorded; an unchecked item is not certified by the current CI result.

## Current verified baseline

- Feature branch: `feature/manufacturing-erp-foundation`
- Baseline commit: `4f5faee7601272104896a27d3f9ce8cd2e404f6b`
- GitHub Actions at the baseline: backend tests, frontend production build and repository build completed successfully.
- Automated coverage added in the latest security regression work: ERP user creation validation, duplicate username rejection, role validation, last-active-admin protection, administrator role updates and disabled-user authentication rejection.
- CI success is not equivalent to a full business workflow, security audit, GST compliance review or production acceptance test.

## Functional acceptance scenarios

### Inventory and purchasing
- [ ] Create material records for FURNITURE, CARPENTRY, STEEL and ALUMINIUM.
- [ ] Reject duplicate SKU values, blank required fields, invalid business units and negative opening stock.
- [ ] Verify receipt increases stock and issue decreases stock.
- [ ] Reject an issue that would make stock negative.
- [ ] Verify adjustments require a non-zero signed delta and a reason.
- [ ] Create a purchase order, receive it in partial and full quantities, and verify stock and PO balances.
- [ ] Verify supplier payments cannot exceed outstanding balances.

### BOM, planning and production
- [ ] Create a BOM for each supported manufacturing business unit.
- [ ] Verify material requirement calculations and shortage quantities against hand calculations.
- [ ] Prevent production from consuming more material than available stock.
- [ ] Verify production order status transitions and reject invalid transitions.
- [ ] Create job cards and verify completed quantity cannot exceed planned quantity.
- [ ] Verify cutting input, usable output, scrap and wastage reconcile.
- [ ] Verify QC accepted, rejected and rework quantities reconcile with inspected quantity.
- [ ] Verify worker attendance and payroll summaries against sample records.

### Finished goods, dispatch and invoicing
- [ ] Verify finished-goods receipts increase finished stock.
- [ ] Reject dispatches for incomplete production orders.
- [ ] Reject dispatch quantities above available finished stock, including repeated and concurrent requests.
- [ ] Verify dispatch decreases finished stock exactly once.
- [ ] Reject invoice quantities above the unbilled dispatched quantity.
- [ ] Verify invoice number uniqueness and GST calculations for intra-state and inter-state transactions.
- [ ] Reject future invoice/payment dates, unsupported GST rates and overpayments.
- [ ] Verify partial and full customer payments update invoice balance and cash-book entries atomically.
- [ ] Review invoice print output with the business's legal seller details, GSTIN, address, HSN/SAC, place of supply and statutory requirements before issuing real tax invoices.

### Accounts, access and audit
- [ ] Reconcile expense entries, expense payments, customer ledger, supplier ledger and cash book.
- [ ] Verify each role can access only its permitted screens and API endpoints; test APIs directly, not only hidden UI elements.
- [ ] Verify disabled accounts cannot authenticate and the last active administrator cannot be removed.
- [ ] Verify audit events capture actor, operation, path and response status without recording passwords or sensitive request bodies.
- [ ] Verify CSV exports contain correct data and safely handle commas, quotes and spreadsheet-formula-like values.
- [ ] Verify session expiry, logout, CSRF protection and unauthorized access handling.

## Production release gates

- [ ] Run all automated tests on the final release commit.
- [ ] Complete authenticated browser E2E tests for each role and core end-to-end business flow.
- [ ] Review database constraints, indexes, migration strategy and transaction/concurrency behavior.
- [ ] Test backup restoration into a separate environment.
- [ ] Configure production secrets through the hosting provider; do not commit credentials.
- [ ] Configure monitoring, error alerts, retention and access review.
- [ ] Complete business review of GST/accounting outputs with a qualified professional.
- [ ] Obtain explicit approval before merging to `main`, deploying or migrating production data.

## Known readiness cautions

- A passing build does not establish that every ERP workflow has been exercised.
- Stock and finished-goods availability checks must be verified under concurrent requests to prevent overselling.
- Printed invoice output is a draft operational document until seller identity and statutory invoice fields are configured and legally reviewed.
- Production use requires reviewed schema migrations and tested backup/restore; automatic ORM schema updates alone are not a release process.
- Use synthetic data in test environments. Never use real customer or employee records for QA fixtures.
