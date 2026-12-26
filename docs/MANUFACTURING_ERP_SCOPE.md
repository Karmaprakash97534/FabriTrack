# FabriTrack Manufacturing ERP — implementation status

This branch starts the manufacturing ERP extension without changing the existing production branch.

## Implemented in this milestone
- Material master for furniture, carpentry, steel, aluminium and general stock.
- Opening stock, receipt, issue and adjustment movements with a non-negative stock guard.
- Low-stock indicators based on configurable reorder levels.
- Supplier master.
- Production orders with business unit, quantity, target date and estimated cost.
- Job cards with production stage, optional worker assignment and quantity progress.
- Admin-only REST API under /api/erp (the existing Spring Security policy protects /api/**).

## API
- GET/POST /api/erp/materials
- POST /api/erp/materials/{id}/movements
- GET /api/erp/materials/{id}/movements
- GET/POST /api/erp/suppliers
- GET/POST /api/erp/production-orders
- PUT /api/erp/production-orders/{id}/status
- GET/POST /api/erp/job-cards
- PUT /api/erp/job-cards/{id}/progress
- GET /api/erp/summary

## Not yet production-complete
This is a foundation milestone, not a certified or finished ERP. Purchase orders and goods-received notes, BOM and routing, cutting lists and yield/wastage, labour attendance/payroll, QC inspections, dispatch, GST-compliant invoicing/credit notes, accounting ledgers, permissions beyond the existing admin role, audit exports, backups/restore drills, frontend workflow integration, and end-to-end tests remain to be implemented and verified. Existing quotations and payment register remain unchanged.

## Safety and deployment
- All changes are isolated on feature/manufacturing-erp-foundation.
- Do not merge or deploy until CI tests, authenticated browser tests, schema review, backup/restore verification and production environment review pass.
- Hibernate ddl-auto=update is not a substitute for reviewed database migrations for production use.
- Use synthetic test data only; never seed real customer records.
