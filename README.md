# Blossom Shop

Full-stack challenge: a small e-commerce API and SPA with product catalog,
JWT authentication, cart and orders.

## Stack

- Backend: Java 21, Spring Boot 3.x, PostgreSQL 16, Flyway, Maven Wrapper
- Frontend: React 18, TypeScript, Vite, Redux Toolkit/RTK Query, Material UI
- Containers: Podman + Podman Compose (`compose.yaml`)

## Quick start

Prerequisites: Podman 5+, `podman-compose`, OpenSSL, and free ports `5173`, `8080`, `5432`.

```bash
cp .env.example .env
./scripts/generate-dev-keys.sh
podman compose up -d --build
```

The generated JWT keys live in `secrets/dev/`, are ignored by Git, and must never be used outside local development.

Open:

- Frontend: http://localhost:5173
- Products: http://localhost:5173/products
- Swagger UI: http://localhost:8080/swagger-ui/index.html
- Backend health: http://localhost:8080/actuator/health

Local seed accounts:

- Admin: `admin@blossom.local` / `Admin12345!`
- User: `user@blossom.local` / `User12345!`

Stop the stack:

```bash
podman compose down
```

If `podman compose` is not available, use `podman-compose` with the same arguments.

## Local development

Frontend on the host:

```bash
cd frontend
npm ci
npm run dev
```

Backend on the host (JDK 21 required; database running in Podman):

```bash
cd backend
./mvnw spring-boot:run
```

Run checks:

```bash
cd backend && ./mvnw verify   # tests + ArchUnit + JaCoCo >=80% lines
cd frontend && npm run typecheck && npm test && npm run build
```

Backend tests use Testcontainers. With rootless Podman, enable the socket first:

```bash
systemctl --user enable --now podman.socket
cd backend
DOCKER_HOST=unix://$XDG_RUNTIME_DIR/podman/podman.sock \
TESTCONTAINERS_RYUK_DISABLED=true \
./mvnw verify
```

## Implemented so far

- Auth API: `register`, `login`, `refresh`, `logout`, `me`, `change-password`
- JWT RS256 access tokens (15 min) and rotating refresh-token cookies with reuse detection
- Account lockout after repeated failures and forced password change support
- Product catalog with physical/digital inheritance, 15 local seed products, name/category/price filters, sorting, pagination, categories and admin CRUD
- Orders API with `Idempotency-Key` replay/conflict semantics, atomic stock reservation, server-side totals, order history and cancellation with stock release
- Swagger UI with Bearer authentication for local/QA
- Frontend: login/register, change password, product catalog, cart, idempotent checkout, order history and cancellation, silent session restore, and correlation references on API errors
- Hardening: one-line JSON access logs with `correlationId`/`userId`, CSP and security headers, forced password change, ArchUnit module boundaries, JaCoCo line-coverage gate at 80%, and JWT key rotation through the JWKS endpoint

## Observability and key rotation

Backend logs are JSON lines to stdout. Every request emits `method`, templated
`path`, `status`, `durationMs`, `correlationId` and, for authenticated calls,
the numeric `userId`; bodies, cookies and tokens are never logged.

Access tokens are signed with the key named by `JWT_KEY_ID`. To rotate without
invalidating sessions, publish the old public key through
`JWT_PREVIOUS_PUBLIC_KEYS` as comma-separated `kid=path` entries, deploy the new
primary key pair, and keep the old entry until all old access tokens expire
(15 minutes):

```bash
JWT_KEY_ID=new-2
JWT_PREVIOUS_PUBLIC_KEYS=old-1=/run/secrets/blossom/old-jwt-public.pem
```

The JWKS endpoint exposes all verification keys; only the primary key signs new
tokens.

## Repository layout

- `backend/` — Spring Boot API
- `frontend/` — React + Vite SPA
- `e2e/` — Playwright (later increments)
- `docs/` — architecture, operations, go-live and theory
- `infra/` — Terraform for the optional AWS platform (later increments)
- `compose.yaml` — local Podman Compose stack

Docker is not required. Route-level code splitting is enabled with
`React.lazy` and `Suspense`.