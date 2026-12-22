# FabriTrack — Fabrication Agency Management (Website + Android)

A starter MVP for a one-stop fabrication agency. It includes:
- Responsive web dashboard (HTML/CSS/JavaScript)
- Spring Boot REST API (Java 17, Maven)
- Android app starter (Kotlin + Jetpack Compose)
- H2 database for local development
- Customer enquiries, workers, projects, quotations and dashboard summary

## Architecture
- Backend: Spring Boot 3.3.5, Java 17, Maven, Spring Data JPA, H2
- Website: static HTML/CSS/JS served by Spring Boot
- Android: Kotlin, Jetpack Compose, Retrofit
- API base URL for Android emulator: `http://10.0.2.2:8080/api/`
- Local browser URL: `http://localhost:8080`

## Run the backend + website
1. Install JDK 17+ and Maven 3.8+.
2. Open a terminal in `backend`.
3. Run: `mvn spring-boot:run`
4. Open `http://localhost:8080`.
5. H2 console (development only): `http://localhost:8080/h2-console`
   - JDBC URL: `jdbc:h2:mem:fabritrack`
   - Username: `sa`
   - Password: leave blank

## Open Android app
1. Open the `android` folder in Android Studio (Giraffe or newer).
2. Let Gradle sync and install the Android SDK requested by the project.
3. Run on an emulator. The app calls the backend at `10.0.2.2:8080`.
4. For a physical phone, change `BASE_URL` in `ApiClient.kt` to your computer's LAN IP, e.g. `http://192.168.1.10:8080/`, and keep both devices on the same Wi-Fi.

## MVP workflows
- Add customer enquiries and review them in the dashboard.
- Add workers with trade, phone and availability.
- Create projects and assign a worker by worker ID.
- Create quotations with quantity, unit rate and calculated total.
- View summary counts and project status.

## Important before real business use
This is a development starter, not a production deployment. Before taking real customer data or payments:
- Add login, role-based access, password hashing and audit logs.
- Add server-side validation, backups, HTTPS, privacy notice and access controls.
- Verify worker identity, skills, references and safety training.
- Use a qualified engineer for structural design, load calculations and approvals.
- Configure GST/tax, invoice numbering and accounting with a professional.
- Do not store card/UPI credentials. Use a compliant payment provider if online payments are added.

## API endpoints
- `GET /api/dashboard`
- `GET, POST /api/enquiries`
- `GET, POST /api/workers`
- `GET, POST /api/projects`
- `GET, POST /api/quotations`

Default CORS allows local Android emulator development.

## Production deployment with Render PostgreSQL

The production profile uses PostgreSQL. Local development continues to use the in-memory H2 database.

In the Render Web Service (or a linked Environment Group), configure these environment variables:

- `SPRING_PROFILES_ACTIVE=prod`
- `DB_URL=jdbc:postgresql://<INTERNAL_HOST>:5432/<DATABASE_NAME>`
- `DB_USERNAME=<POSTGRES_USERNAME>`
- `DB_PASSWORD=<POSTGRES_PASSWORD>`

Use the PostgreSQL **Internal Host**, database name, username and password shown by Render. The `DB_URL` value must be a JDBC URL beginning with `jdbc:postgresql://`; do not paste a Render `postgres://` or `postgresql://` connection URI unchanged. Keep credentials only in Render environment variables—never commit them to Git.

After linking the Environment Group to the Web Service, deploy the feature branch in a staging service and verify the health endpoint and create/read enquiry flow before merging to `main`. Do not switch the live service until those checks pass.
