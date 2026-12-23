# FabriTrack React frontend

The public homepage is built with React 18 and Vite. The Spring Boot application continues to serve the compiled frontend from its static resources.

## Local frontend development

1. Open a terminal in `frontend`.
2. Run `npm install`.
3. Run `npm run dev` for the Vite development server.
4. Run `npm run build` to create the production bundle in `frontend/dist`.

The production Docker build compiles the React app and copies its output into the Spring Boot static resources before packaging the backend.

## Existing portals

The customer portal (`/customer.html`) and admin dashboard (`/admin.html`) remain on their existing implementation during this gradual migration. Their authentication, API routes and workflows are not intentionally changed by the React homepage work.

Angular is not included: React and Angular are alternative frontend frameworks, and using both for the same screens would add unnecessary bundle size and maintenance complexity.
