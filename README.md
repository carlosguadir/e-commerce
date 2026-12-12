# Blossom Shop

Full-stack challenge: a small e-commerce API and SPA with product catalog,
JWT authentication, cart and orders.

## Stack

- Backend: Java 21, Spring Boot 3.x, PostgreSQL 16, Flyway, Maven Wrapper
- Frontend: React 18, TypeScript, Vite, Redux Toolkit/RTK Query, Material UI
- Containers: Podman + Podman Compose (`compose.yaml`)

## Quick start

Prerequisites: Podman 5+, `podman-compose`, and free ports `5173`, `8080`, `5432`.

```bash
cp .env.example .env
podman compose up -d --build
```

Open:

- Frontend: http://localhost:5173
- Backend health: http://localhost:8080/actuator/health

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
cd backend && ./mvnw verify
cd frontend && npm run typecheck && npm test && npm run build
```

## Repository layout

- `backend/` — Spring Boot API
- `frontend/` — React + Vite SPA
- `e2e/` — Playwright (later increments)
- `docs/` — architecture, operations, go-live and theory
- `infra/` — Terraform for the optional AWS platform (later increments)
- `compose.yaml` — local Podman Compose stack

Docker is not required.
