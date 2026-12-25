# FabriTrack

FabriTrack is a web-based fabrication enquiry and project-management platform. Live website: https://fabritrack-c0kv.onrender.com/

## Product overview

Customers can submit fabrication enquiries and follow their work. Administrators manage enquiries, quotations and projects.

### Implemented web capabilities

- Responsive public website with fabrication service information.
- Customer registration and sign-in, including Google sign-in integration (requires OAuth credentials and provider configuration).
- Public fabrication enquiry submission with server-side validation.
- Customer portal for viewing the signed-in customer's own projects, enquiries and quotations.
- Admin area protected by Spring Security.
- Enquiry, project and quotation management APIs.
- Quotation PDF generation and customer ownership checks.
- Project progress updates and customer feedback flow.
- Admin analytics for enquiry/project/quotation summaries and status breakdowns.
- SEO resources including sitemap and robots.txt.

Feature availability depends on production configuration. Admin-only and customer-only workflows require authenticated accounts.

## Technology

- Frontend: React 18, Vite 6.
- Backend: Java 17, Spring Boot 3.3.5, Spring Security, Spring Data JPA, Bean Validation.
- Database: PostgreSQL driver for hosted deployment; H2 dependency for local/test use.
- Android starter: Kotlin, Jetpack Compose and Retrofit (release readiness has not been established).
- Build/deployment: Maven, Docker and GitHub Actions; hosted on Render.

## Live links

- Public website: https://fabritrack-c0kv.onrender.com/
- Customer portal: https://fabritrack-c0kv.onrender.com/customer.html
- Login: https://fabritrack-c0kv.onrender.com/login.html
- Admin dashboard (authentication required): https://fabritrack-c0kv.onrender.com/admin.html

## Local development

Requirements: JDK 17 and Maven. For frontend development, Node.js 20 or compatible.

Backend:
```bash
cd backend
mvn test
mvn spring-boot:run
```

Frontend:
```bash
cd frontend
npm ci
npm run build
npm run dev
```

The Dockerfile builds the frontend and packages the Spring Boot application. Review `backend/src/main/resources/application.properties` and the security configuration before setting up a new environment.

## Deployment configuration

Production configuration is environment-specific. Review the required administrator password and database settings. For HTTPS deployments, set `SESSION_COOKIE_SECURE=true` in the hosting provider so the customer session cookie is sent only over HTTPS. The application also sets HttpOnly, SameSite=Lax and a 30-minute session timeout. For local plain-HTTP development, leave `SESSION_COOKIE_SECURE=false`. Google sign-in requires Google OAuth client credentials and this authorised redirect URI:

`https://fabritrack-c0kv.onrender.com/login/oauth2/code/google`

Never commit credentials, API keys, database passwords or customer data to source control. Rotate secrets during ownership transfer.

## Security and operational notes

- Admin routes and APIs are protected by Spring Security.
- Customer data access is scoped to the authenticated customer in relevant portal endpoints.
- Public enquiry submissions have server-side validation and trusted fields are assigned by the server.
- Before commercial handover, perform authenticated browser tests for admin and customer journeys, verify production database backup/restore, check OAuth configuration, rotate credentials and review privacy/legal obligations.
- Do not use real customer information in tests without permission.
- The Android project is a starter component; do not represent it as a published or production-certified app without separate release and device testing.

## Engineering roadmap

See [docs/DSA_AWS_ROADMAP.md](docs/DSA_AWS_ROADMAP.md) for the staged DSA and AWS plan. The public website showcase distinguishes planned integrations from services that have actually been provisioned and tested.

## Buyer due diligence

See [docs/SALE_BRIEF.md](docs/SALE_BRIEF.md) for buyer-facing scope, verification gaps and a secure handover checklist.

A sale agreement should define the exact assets transferred, payment milestones, hosting/domain responsibility, support period, third-party account ownership, customer-data handling and liability. Do not transfer production credentials or customer data before a written agreement and secure handover process.
