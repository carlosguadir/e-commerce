# Blossom Shop

Full-stack challenge: a small e-commerce API and SPA with product catalog,
JWT authentication, cart and idempotent orders.

## Stack

- Backend: Java 21, Spring Boot 3.5, PostgreSQL 16, Flyway, Maven Wrapper
- Frontend: React 18, TypeScript, Vite, Redux Toolkit/RTK Query, Material UI
- Containers: Podman + Podman Compose (`compose.yaml`)
- Tests: JUnit 5, Testcontainers, ArchUnit, JaCoCo, Vitest/RTL, Playwright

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

## API

All errors are RFC 7807 `ProblemDetail` documents with `code`, `correlationId` and optional `errors[]`/`conflicts[]`.

| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/api/auth/register` | public | Creates a USER; returns access token + refresh cookie |
| POST | `/api/auth/login` | public | Generic errors, lockout after 5 failures |
| POST | `/api/auth/refresh` | refresh cookie | Rotating token, reuse detection, Origin check |
| POST | `/api/auth/logout` | cookie | Revokes the current refresh token family |
| GET | `/api/auth/me` | Bearer | Current user; allowed during forced password change |
| POST | `/api/auth/change-password` | Bearer | Revokes all refresh tokens |
| PUT | `/api/auth/privacy-consent` | Bearer | Records or withdraws privacy consent |
| GET | `/api/products` | public | `name`, `category`, `minPrice`, `maxPrice`, `page`, `size`, `sort`; `includeInactive` is ADMIN-only |
| GET | `/api/products/{id}` | public | Active products unless the caller is ADMIN |
| GET | `/api/products/categories` | public | Active categories |
| POST/PUT/DELETE | `/api/products[/{id}]` | ADMIN | Physical/digital validation; DELETE is logical |
| POST | `/api/orders` | Bearer | Requires `Idempotency-Key`; 201, replay 200, conflict 422 |
| GET | `/api/orders/me` | Bearer | Paginated history, newest first |
| GET | `/api/orders/{id}` | owner/ADMIN | Foreign orders return 404 |
| POST | `/api/orders/{id}/cancel` | owner/ADMIN | Only `CREATED`; restores stock |
| GET | `/.well-known/jwks.json` | public | Verification keys only |
| GET | `/actuator/health` | public | Liveness/readiness |

## Environment variables

| Variable | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `local` in Compose | `local`/`qa` enable seed; `prod` disables Swagger |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | local Compose values | PostgreSQL connection |
| `APP_CURRENCY` | `USD` | Single store currency |
| `APP_VERSION` | `dev` | Emitted in structured logs |
| `JWT_ISSUER`, `JWT_AUDIENCE` | `blossom-api`, `blossom-web` | Token validation |
| `JWT_KEY_ID` | `dev-1` | Key id used for signing |
| `JWT_PRIVATE_KEY_PATH`, `JWT_PUBLIC_KEY_PATH` | Compose secrets | PEM key pair |
| `JWT_PRIVATE_KEY_PEM`, `JWT_PUBLIC_KEY_PEM` | empty | Inline PEM alternative for Lambda deployments |
| `JWT_PREVIOUS_PUBLIC_KEYS` | empty | Comma-separated `kid=path` keys accepted during rotation |
| `REFRESH_COOKIE_SECURE` | `false` locally | Must be `true` behind HTTPS |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Allowed browser origins |
| `REQUIRE_PRIVACY_CONSENT` | `false` | Requires the registration checkbox |
| `VITE_ANALYTICS_ENABLED` | unset (disabled) | Build-time flag that enables Mixpanel |
| `VITE_MIXPANEL_TOKEN` | unset | Build-time Mixpanel project token; supply via CI secret |

Never commit real secrets, `.env` files or PEM keys. QA/Prod secrets belong in AWS Secrets Manager.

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

Containerized hot reload (both apps, no image rebuilds):

```bash
podman compose down
podman compose -f compose.dev.yaml up
```

- Frontend runs the Vite dev server on `http://localhost:5173` with HMR; edits under `frontend/` apply instantly.
- Backend runs `mvn spring-boot:run` with DevTools in a Maven container; a watcher recompiles `backend/src` and DevTools restarts the context.
- `m2_data` and `frontend_node_modules` are named volumes, so dependencies survive restarts; the first run downloads them.
- The dev stack reuses the `blosson` project and `db_data` volume from `compose.yaml`, so stop the production stack first.
- If file changes are not detected, start with `VITE_USE_POLLING=true`.
- Override ports with `FRONTEND_PORT`, `BACKEND_PORT` or `DB_PORT`.

## Tests

Backend (unit, repository, web integration, concurrency, architecture and coverage gate):

```bash
cd backend && ./mvnw verify
```

`verify` runs 69 tests, ArchUnit rules and a JaCoCo line-coverage gate of 80%; the current suite is around 93%. The HTML report is in `backend/target/site/jacoco/index.html`.

Testcontainers uses Podman's rootless socket:

```bash
systemctl --user enable --now podman.socket
cd backend
DOCKER_HOST=unix://$XDG_RUNTIME_DIR/podman/podman.sock \
TESTCONTAINERS_RYUK_DISABLED=true \
./mvnw verify
```

Frontend:

```bash
cd frontend
npm run lint
npm run typecheck
npm run test:coverage   # HTML report in frontend/coverage/index.html
npm run build
npm audit --audit-level=high
```

End-to-end (Playwright, Chrome stable, stack running):

```bash
cd e2e
npm ci
npx playwright install ffmpeg
npm test                 # 9 scenarios, parallel
npm run test:headed      # watch the browser
npm run report           # HTML report
```

Set `E2E_BASE_URL` to point at another environment. The scenarios cover registration/login/logout, catalog filters, product → cart → remove, checkout → history → cancellation, protected routes and validation errors, USER-vs-ADMIN authorization via the API, idempotent double submission, privacy-consent revocation, and correlation-id propagation from the SPA.

CI runs four jobs: backend `verify`, frontend lint/typecheck/tests-with-coverage/build/audit, Terraform `fmt`/`validate`, and E2E against a Podman Compose stack; the frontend coverage report, Playwright traces/videos and the stack log are uploaded as artifacts.

## Demo

The recorded walkthrough and captures are in [`docs/demo`](docs/demo):

- [`blossom-demo.webm`](docs/demo/blossom-demo.webm) — register → search → cart → order → history → cancel
- `01-register.png`, `02-products.png`, `03-product.png`, `04-cart.png`, `05-orders.png`, `06-order-cancelled.png`

Regenerate them with:

```bash
cd e2e
npm run demo
npm run demo:collect
```

## Implemented so far

- Auth API: `register`, `login`, `refresh`, `logout`, `me`, `change-password`
- JWT RS256 access tokens (15 min) and rotating refresh-token cookies with reuse detection
- Account lockout after repeated failures and forced password change support
- Product catalog with physical/digital inheritance, 15 local seed products, name/category/price filters, sorting, pagination, categories and admin CRUD
- Orders API with `Idempotency-Key` replay/conflict semantics, atomic stock reservation, server-side totals, order history and cancellation with stock release
- Swagger UI with Bearer authentication for local/QA
- Frontend: login/register, change password, account and privacy-consent settings, product catalog, cart, idempotent checkout, order history and cancellation, silent session restore, global error boundary, and a correlation id on every API call
- Mixpanel analytics behind explicit privacy consent: typed events (`product_viewed`, `add_to_cart`, `checkout_started`, `order_placed`, `order_cancelled`), no PII, SDK disabled without consent and in CI/E2E (no token)
- Hardening: one-line JSON access logs with `correlationId`/`userId`, CSP and security headers, forced password change, revocable privacy consent, ESLint (including `react/no-danger`), ArchUnit module boundaries, JaCoCo line-coverage gate at 80%, and JWT key rotation through the JWKS endpoint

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

## Design decisions

- **Modular monolith.** Packages by feature (`auth`, `catalog`, `orders`, `user`, `shared`) with classic layers. Cross-module calls go through `ProductApi`/`UserApi`; ArchUnit fails the build if an internal type or a repository leaks through a controller.
- **JWT with short access tokens.** RS256, `iss`/`aud`/`sub`/`role`/`jti`, 15-minute TTL, JWKS discovery, and refresh tokens stored only as hashes in rotating families. Reuse revokes the family.
- **Idempotent orders.** The server stores a canonical request hash per `(user, Idempotency-Key)` for 24 h. Replays return the original order with `Idempotent-Replayed: true`; a different body is a 422.
- **Stock safety.** Decrements happen in the order transaction with `@Version`; one optimistic retry is allowed, and exhausted conflicts return 409 with per-product details. Cancellation restores stock exactly once.
- **Server-side money.** Prices and names are snapshotted into `OrderItem`; totals are recalculated with `BigDecimal` scale 2. Client prices are informative only.
- **Error and correlation contract.** `ProblemDetail` plus `X-Correlation-Id`; the frontend sends the header on every call and shows a copyable reference on failures.
- **Privacy consent.** Consent is stored as a timestamp, returned with the user, and can be accepted or withdrawn from the account page through `PUT /api/auth/privacy-consent`.
- **Frontend state split.** RTK Query owns server data; Redux slices own auth and cart. Access tokens live in memory only, the cart is persisted per user, and the anonymous cart merges on login.
- **Product inheritance.** JPA `SINGLE_TABLE` with a discriminator; subtype fields are validated at the service boundary and the type is immutable.
- **Observability and headers.** JSON logs to stdout, request access lines with templated paths, strict SPA CSP, API CSP, HSTS and a JaCoCo/ArchUnit gate.

## Challenges and follow-ups

- Rootless Podman needed fully qualified image names and a Testcontainers socket override (`TESTCONTAINERS_RYUK_DISABLED`, `TESTCONTAINERS_HOST_OVERRIDE`).
- Concurrent idempotent submissions race on the unique key; the service resolves the winner with a bounded wait and returns the replay instead of creating a second order.
- Hibernate cannot paginate a collection fetch correctly; order history loads the page first and enriches items with a second query.
- Flyway ordered the original seed as V1000; it is now a repeatable migration so future schema versions apply cleanly.
- The E2E suite caught two UI bugs that unit tests missed: stale URL filters when two filters changed quickly, and an empty error alert rendering on every form.
- Two tool choices are deliberate: explicit mappers instead of MapStruct (small polymorphic mappings and no generated code), and `fetch` stubs instead of MSW (tests isolate the API boundary; Playwright covers real integration).
- Production follow-up: public product responses still include `downloadUrl`, per the current contract; it should be hidden until purchase.
- Lambda follow-up: `@Scheduled` is fine in local/QA containers, but the idempotency cleanup must move to EventBridge Scheduler (dedicated Lambda or IAM-authenticated internal endpoint) when the AWS compute module is implemented.
- Block B scaffolding lives in `infra/` (validated Terraform, no AWS resources created or applied); Datadog/Mixpanel and the rest of Block C remain pending.

## Documentation

- [``]() — repository pattern, JPA vs Hibernate, React, delivery plan
- [`docs/architecture.md`](docs/architecture.md) — ADRs and AWS reference architecture
- [`docs/operations.md`](docs/operations.md) — correlation, logging, monitoring and support runbook
- [`docs/go-live.md`](docs/go-live.md) — pipelines, DR, privacy and Go/No-Go checklist
- [`infra/README.md`](infra/README.md) — AWS Terraform bootstrap, environments, deploy workflow and known gaps
- [`plan.md`](plan.md) — Block A execution plan

## Repository layout

- `backend/` — Spring Boot API
- `frontend/` — React + Vite SPA
- `e2e/` — Playwright scenarios, page objects and demo recorder
- `docs/` — architecture, operations, go-live, theory and demo artifacts
- `infra/` — validated Terraform for the optional AWS platform (Block B, not applied)
- `compose.yaml` — local Podman Compose stack

Docker is not required. Route-level code splitting is enabled with
`React.lazy` and `Suspense`.
