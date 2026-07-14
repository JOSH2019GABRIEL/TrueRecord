# RecordIQ Platform — Phase 1 (Foundation)

Implements the four Phase 1 deliverables from the platform spec's roadmap:

1. **Authentication & RBAC** — JWT login/refresh, five roles (`ADMIN`,
   `DATA_MANAGER`, `REVIEWER`, `VIEWER`, plus cross-tenant `PLATFORM_ADMIN`),
   account lockout after repeated failed logins.
2. **Licensing module** — offline-issued, RSA-signed license files; signature
   re-verified on every gated check (never trusts a cached flag); enforces
   user-seat and (hook for) record limits; machine-fingerprint binding for
   on-premise deployments.
3. **Organization & multi-tenancy scaffolding** — every tenant-owned table
   carries `organization_id`, enforced structurally by a Hibernate `@Filter`
   bound to the authenticated request's tenant, not by remembering a `WHERE`
   clause in each query.
4. **CSV/Excel import** — async upload → schema detection → encoding
   detection → row validation → ingestion, pollable via a job status
   endpoint so the UI never blocks on large files.

Also included, because the spec's design principles ("auditable by
construction", "async by default") only work if they're there from day one:
an append-only audit log written by every state-changing service call.

## Repository layout

```
backend/    Spring Boot 3 / Java 21 API
frontend/   React 18 (Vite) admin console
tools/license-issuer/   Standalone offline license-signing CLI (JDK only)
docker-compose.yml       Postgres + backend for local dev
```

## Running it

### 1. Database + backend (Docker)

```bash
docker compose up --build
```

This starts Postgres and the backend on `http://localhost:8080`. Liquibase
applies the schema automatically on boot (see
`backend/src/main/resources/db/changelog/`).

**Without Docker**, run Postgres yourself and:

```bash
cd backend
mvn spring-boot:run
# reads DB_URL / DB_USERNAME / DB_PASSWORD / JWT_SECRET from the environment,
# see application.yml for defaults and every other override
```

### 2. Frontend

```bash
cd frontend
npm install
npm run dev
```

Opens on `http://localhost:5173`, proxying `/api/*` to the backend.

### 3. Create your first organization

Visit `/signup` in the frontend (or `POST /api/v1/auth/signup`) to create an
organization and its first `ADMIN` user. From there you can create projects,
invite users, and upload a CSV/Excel file to see an end-to-end import.

### 4. Licensing

The app boots and lets you sign up / log in without a license, but
`LicenseService.requireActiveLicense(...)` blocks import and new-user-seat
creation until one is applied. To issue one for local testing:

```bash
cd tools/license-issuer
./generate-keypair.sh
cp keys/license-public.pem ../../backend/src/main/resources/licensing/license-public.pem
javac IssueLicense.java
java IssueLicense --private-key keys/license-private.pem \
  --license-key RIQ-DEV-0001 --org-id <your org's UUID from GET /api/v1/organizations/current> \
  --org-slug <your-slug> --tier ENTERPRISE --valid-days 365 --max-users 25
```

Then paste the two printed Base64 blobs into **License → Apply a license** in
the app. Restart the backend after copying in the public key.

## What's deliberately out of scope for Phase 1

Per the roadmap, field mapping, the deduplication/matching engine, review
workflows, connectors beyond CSV/Excel, and reporting land in later phases.
This codebase leaves clean seams for them: `Dataset`/`ImportedRecord` exist
so Phase 3's matching engine has something to run against, and
`LicenseService.requireFeature(...)` is already wired up to gate
not-yet-built features like photo matching or SSO the moment they exist.

## Design choices worth knowing about

- **Tenant isolation** is enforced at the Hibernate layer
  (`TenantAwareEntity` + `TenantHibernateFilterAspect`), not just by
  convention in each repository method — see the class-level Javadoc on
  both for why.
- **Licenses are re-verified, not cached-and-trusted**: every
  `requireActiveLicense` call re-checks the RSA signature and expiry against
  the stored signed blob. A license row in Postgres is a cache of a fact,
  never the fact itself.
- **Imports run off the request thread** (`ImportProcessingService`, a
  dedicated `importTaskExecutor` pool) and manually re-establish tenant
  context, since neither the servlet filter chain nor Spring Security runs
  on a background thread.
- **Audit logging has one write path** (`AuditService`) so no state-changing
  code path can quietly skip it.
