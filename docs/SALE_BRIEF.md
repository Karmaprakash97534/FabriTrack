# FabriTrack — Buyer Information Brief

## Product

FabriTrack is a fabrication-focused web platform intended to connect customer enquiries with workshop and project workflows.

Live deployment: https://fabritrack-c0kv.onrender.com/

## Current product scope

The repository contains these web application components:

- Public responsive website and fabrication service information.
- Customer registration and sign-in, with Google OAuth integration requiring provider credentials.
- Fabrication enquiry submission and server-side validation.
- Customer portal with customer-scoped access to enquiries, projects and quotations.
- Protected administrator area.
- Enquiry, project and quotation management APIs.
- Quotation PDF generation.
- Project progress updates and customer feedback.
- Admin analytics for enquiry, project and quotation summaries.
- SEO resources including sitemap and robots.txt.

The repository also contains an Android Kotlin/Jetpack Compose starter project. Its release readiness and complete end-to-end operation have not been established; it is not represented as a published Play Store app.

## Technology and delivery

- React 18 and Vite 6 frontend.
- Java 17 and Spring Boot 3.3.5 backend.
- Spring Security, Spring Data JPA and Bean Validation.
- PostgreSQL support for hosted deployment and H2 dependency for local/test use.
- Maven, Docker and GitHub Actions.
- Current hosting: Render.

## Public deployment

- Homepage: https://fabritrack-c0kv.onrender.com/
- Customer portal: https://fabritrack-c0kv.onrender.com/customer.html
- Login: https://fabritrack-c0kv.onrender.com/login.html
- Admin dashboard: https://fabritrack-c0kv.onrender.com/admin.html (authentication required)

The deployment was observed in Render's Live state. Public homepage and portal/login routes loaded in basic page checks. This is not equivalent to a complete authenticated end-to-end acceptance test.

## Verification still required before acceptance

1. Sign in with an authorised admin account and verify analytics cards and status breakdowns in a real browser.
2. Test customer registration/login, enquiry submission, customer-scoped project/quotation views and quotation PDF download using an approved test account and safe test data.
3. Verify Google OAuth with the buyer's own OAuth project and redirect URI.
4. Verify production database backup and restore, environment variables, domain ownership, TLS and monitoring.
5. Perform separate Android build/device QA if the Android starter is included in the sale.
6. Review security, privacy notice, terms, data retention and legal obligations with qualified professionals.

Do not claim these checks have passed until evidence is collected.

## Suggested transaction scope

The parties should explicitly list which assets are included:

- Source-code repository and commit history.
- Website source and build/deployment configuration.
- Backend source and database schema.
- Android starter source, only if agreed.
- Domain name and hosting account, only if transferable and agreed.
- Branding, artwork and documentation, subject to third-party licence review.
- Agreed post-sale support and defect warranty period.

Third-party services, hosting subscriptions, OAuth projects, social accounts, domains and customer data are not automatically transferred by transferring source code.

## Secure handover checklist

- Sign a written asset-purchase and intellectual-property assignment agreement.
- Confirm rights to transfer all included code, images, fonts and dependencies.
- Agree price, payment milestones, taxes, escrow/holding arrangements if used, acceptance criteria and refund terms.
- Decide whether the buyer receives a repository transfer or a clean source-code export.
- Transfer domain/hosting only through official provider ownership-transfer processes.
- Create buyer-owned production credentials; rotate administrator, database, OAuth and deployment secrets.
- Back up the database and agree whether any customer data is included. Prefer a clean database unless lawful, documented transfer is necessary.
- Remove seller access only after payment and transfer acceptance, and verify buyer access.
- Record final commit SHA, deployment details, known limitations and handover date.

## Commercial note

Any asking price is a negotiation proposal, not an independently verified valuation. Value depends on verified functionality, code quality, ownership/IP clarity, customer traction, revenue, operating costs, support obligations and buyer-specific fit. This brief does not represent that FabriTrack currently has revenue or a paying customer base.
