# FabriTrack B2B Sales Pipeline — Implementation Plan

## Goal

Help the FabriTrack team convert manufacturing-company enquiries into qualified conversations and paid customers. This document is a product specification, not a claim that the features are already implemented.

## Current baseline

The repository already contains a public fabrication enquiry form, a workshop-partner enquiry form, customer and admin areas, and a product demo route. The first sales-system increment should reuse the existing secure backend and enquiry model where practical rather than creating a second, disconnected lead store.

## Phase 1 — Lead pipeline (first implementation)

### Lead record

Capture only business information needed for B2B follow-up:

- Company / workshop name
- Contact person and business email
- Phone number (optional until required for a call)
- City and industry segment
- Company size / number of users (optional)
- Interest areas: inventory, purchasing, production, job cards, quality, dispatch, reporting
- Lead source: website, referral, outbound email, event, other
- Owner / assigned salesperson
- Status: New, Contacted, Qualified, Demo Scheduled, Demo Completed, Proposal Sent, Won, Lost
- Next follow-up date
- Short notes and created / updated timestamps

Do not store passwords, payment-card data, or unnecessary personal information in lead notes.

### Lead workflow

1. Create a lead from a website enquiry or an authorised admin entry.
2. Assign an owner and set the next action.
3. Record calls, emails, and meeting outcomes as dated activities.
4. Move the lead through the statuses above.
5. Require a reason when a lead is marked Lost.
6. Show overdue follow-ups and leads with no next action.

### Admin UI

- Search by company, contact, city, status, owner, and source.
- Filter by status and next follow-up date.
- Show a compact pipeline board and a table view.
- Lead detail view with activity timeline and next-action editor.
- Export only authorised business records; log exports where feasible.

## Phase 2 — Demo booking

- Public demo request form asks for company, contact name, business email, preferred date/time, timezone, and modules of interest.
- Show a clear confirmation after submission.
- Admin can confirm, reschedule, or cancel a request.
- Send a calendar invitation only after a human confirms the slot.
- Do not promise live calendar sync until an integration is configured and tested.

## Phase 3 — Follow-up reminders and templates

- Admin-configurable reminder intervals (suggested: 2, 5, and 10 business days).
- Reminder queue shows due / overdue work; it must not send unsolicited email automatically by default.
- Provide editable email templates for first contact, demo invitation, post-demo recap, and proposal follow-up.
- Record email outcome manually or through a verified Gmail integration; never mark an email sent unless the provider confirms it.

## Phase 4 — Sales analytics

Track:
- Leads by source and industry
- Lead-to-demo conversion
- Demo-to-proposal conversion
- Proposal-to-customer conversion
- Average time in each stage
- Overdue follow-ups
- Won / lost reasons

Do not display fabricated revenue, conversion rates, or customer counts. Use real recorded data and clearly label empty datasets.

## Security and privacy requirements

- Only authenticated admins / authorised sales users can access the pipeline.
- Enforce access control on the server, not only by hiding UI elements.
- Validate and length-limit every input.
- Escape user-entered content in rendered views.
- Keep secrets out of source control and logs.
- Do not expose one company's lead or contact details to another customer.
- Provide a retention / deletion process appropriate to applicable privacy obligations.
- Use synthetic test data in staging.

## Acceptance criteria

- An authorised admin can create, view, edit, assign, search, and filter leads.
- A lead can move through each defined status and retains an activity history.
- A follow-up date can be saved and overdue items are visible.
- A demo request can be submitted and reviewed by an admin.
- No email or calendar invitation is sent without an explicit human action.
- Unauthenticated users cannot access lead records or admin APIs.
- Existing customer enquiry, login, quotation, and project workflows continue to pass regression tests.

## Delivery sequence

1. Inspect existing enquiry entities, repositories, controllers, security rules, and admin UI.
2. Implement the smallest secure lead model and admin API in a feature branch.
3. Add backend validation and access-control tests.
4. Add admin pipeline UI and frontend build tests.
5. Test on staging with synthetic data.
6. Request explicit approval before any production deployment or production data migration.
