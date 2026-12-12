# Plan de ejecución – Challenge Full Stack Java + React (Blossom)

> Versión 5.3 · Bloque A (challenge) · 2026-12-12.
> Cambios v5.3: andamiaje Terraform del Bloque B (`infra/`) validado, sin aplicar ni crear recursos AWS.
> Cambios v5.2: consentimiento de privacidad revocable, `mustChangePassword` en el JWT, cierre de huecos de calidad (ESLint, ErrorBoundary, cobertura frontend) y mappers/stubs documentados como decisión final.
> Cambios v5.1: Podman en lugar de Docker; implementación por incrementos con commits agrupados por tipo de cambio.
> Plataforma AWS, operación y go-live: `docs/architecture.md`, `docs/operations.md`, `docs/go-live.md`.
> Estado: Bloque A completo. El andamiaje del Bloque B vive en `infra/` y está validado localmente; no se han creado recursos AWS ni se aplicará Terraform hasta cerrar §13.

## Índice
0. Alcance y prioridades
1. Stack y decisiones cerradas
2. Repositorio
3. Modelo de datos y reglas
4. Contrato de API
5. Backend
6. Seguridad
7. Frontend
8. Pruebas
9. Observabilidad
10. CI
11. Cronograma, entregables y riesgos
12. Definition of Done
13. Decisiones de negocio pendientes

---

## 0. Alcance y prioridades

El enunciado evalúa Backend 40 %, Frontend 40 %, Documentación y teoría 20 %, más extras.

| Bloque | Contenido | ¿Requisito del challenge? |
|---|---|---|
| **A. Entregable** | Backend, frontend, tests ≥80 %, README, teoría, demo, Podman Compose, Swagger, Playwright | Sí — este documento |
| **B. Plataforma** | Diseño AWS, Terraform (`infra/`), pipelines QA/Prod | No; extra (`docs/architecture.md`, `docs/go-live.md`) |
| **C. Hardening** | Operación, privacidad, DR, go-live | No; `docs/go-live.md` |

**Prioridades (MoSCoW)**
- **Must:** entidades y relaciones con herencia, CRUD y búsqueda de productos, registro/login con JWT (refresh rotativo incluido), crear orden e historial, 5 pantallas, validaciones, estados de carga/error, tests backend ≥80 %, README, demo.
- **Should:** Swagger, Podman Compose, Playwright (flujo principal), tests frontend, responsive, ArchUnit.
- **Could (extras/plataforma; condición de go-live):** rate limiting en WAF, ZAP baseline, canary, Datadog/Mixpanel.
- **Won't (en el challenge):** pagos, correo, panel admin en UI, i18n.

## 1. Stack y decisiones cerradas

| Área | Decisión |
|---|---|
| Backend | Java 21, Spring Boot 3.x, Maven + Maven Wrapper |
| Persistencia | PostgreSQL 16, Spring Data JPA/Hibernate, Flyway (incluye `pg_trgm`) |
| Mapeo/DTOs | Mappers manuales explícitos (mapeo polimórfico y moneda configurable; sin generación de código), DTOs como `record` |
| Seguridad | Spring Security, JWT RS256 con `oauth2-resource-server`, BCrypt ≥12 |
| Docs API | springdoc-openapi; Swagger en local/QA; contrato normativo en §4 |
| Tests backend | JUnit 5, Mockito, MockMvc, Testcontainers, ArchUnit, JaCoCo ≥80 % de líneas |
| Frontend | React 18, TypeScript, Vite; Node.js 24 LTS (mín. 22), npm con `package-lock.json` |
| Estado/UI/formularios | Redux Toolkit + RTK Query; Material UI; React Hook Form + Zod |
| Tests frontend | Vitest + React Testing Library con stubs de `fetch`; Playwright cubre la integración real |
| E2E | Playwright |
| Contenedores | Podman 5+ (`podman compose`; alternativa `podman-compose`) con `compose.yaml` |
| Nube/IaC | AWS serverless + Terraform (`docs/architecture.md`) |
| CI/CD | GitHub Actions + OIDC |
| Idioma | README y UI en inglés; plan interno en español |
| Herencia | `Product` → `PhysicalProduct`/`DigitalProduct` (`SINGLE_TABLE`, tipo inmutable) |
| Tipos frontend | Manuales contra §4; codegen OpenAPI opcional |
| CSP | `script-src 'self'`; `style-src 'self' 'unsafe-inline'` por Emotion/MUI |

Decisiones cerradas de plataforma (VPC endpoint, Datadog, Mixpanel US, dominio CloudFront, bootstrap de Terraform) están en los documentos de soporte. Reproducibilidad: `./mvnw`, `package-lock.json`, `engine-strict` e imágenes base fijadas por digest.

## 2. Repositorio

```
/
├── backend/               # Spring Boot (Maven)
├── frontend/              # React + Vite + TS
├── e2e/                   # Playwright
├── infra/                 # Terraform (bootstrap/ y módulos: network, database, compute, edge, iam-oidc, observability)
├── docs/
│   ├── architecture.md    # AWS, escalabilidad y ADRs
│   ├── operations.md      # CloudWatch, Datadog, Mixpanel, runbook
│   ├── go-live.md         # pipelines de despliegue y Bloque C
│   ├──   # respuestas teóricas
│   ├── runbooks/          # rollback, restauración, rotación JWT, incidentes
│   └── demo/              # video / capturas
├── scripts/               # generate-dev-keys.sh, smoke, utilidades
├── .github/workflows/
├── compose.yaml
└── README.md
```

## 3. Modelo de datos y reglas

### 3.1 Entidades
- **User:** `id`, `name`, `email` (único, normalizado a minúsculas), `passwordHash`, `role` (USER/ADMIN), `mustChangePassword`, `failedLoginAttempts`, `lockedUntil`, `createdAt`, `updatedAt`.
- **Product** (`SINGLE_TABLE`, discriminador `type`: `PHYSICAL`/`DIGITAL`): `id`, `name`, `description`, `price` (`NUMERIC(12,2)`), `stock` (≥0), `category`, `imageUrl` (nullable, mismo dominio o asset local), `active`, `version` (`@Version`). Sin moneda por producto: una sola, `app.currency`. Subclases: `PhysicalProduct` (`weightKg`), `DigitalProduct` (`downloadUrl`). El `type` es inmutable.
- **Order:** `id`, `user`, `status`, `total`, `currency` (snapshot de `app.currency`), `version` (`@Version`), `createdAt`, `updatedAt`.
- **OrderItem:** `order`, `product`, `productName` (snapshot), `quantity`, `unitPrice` (snapshot del precio).
- **RefreshToken:** `id`, `user`, `familyId`, `tokenHash`, `expiresAt`, `revokedAt`, `replacedBy`.
- **IdempotencyKey:** `userId`, `key`, `requestHash`, `orderId`, `createdAt`, `expiresAt` (TTL 24 h; único por `userId + key`).
- Relaciones: User 1—N Order · Order 1—N OrderItem · OrderItem N—1 Product.

### 3.2 Reglas de dominio

| Tema | Regla |
|---|---|
| **Dinero** | `BigDecimal` + `NUMERIC(12,2)`; una sola moneda (`app.currency`, USD por defecto); redondeo escala 2 `HALF_UP`; el total siempre lo calcula el servidor. |
| **Baja de productos** | `DELETE` = baja lógica (`active=false`). Nunca borrado físico si existe en órdenes. Los endpoints públicos solo listan activos; `includeInactive` es solo para ADMIN. |
| **Herencia** | `type` inmutable; `weightKg` solo en físicos y `downloadUrl` solo en digitales; cambiar de tipo = crear otro producto. |
| **Stock** | `CHECK (stock >= 0)`; descuento atómico con `@Version`; conflicto → un reintento y, si persiste, 409 `CONCURRENT_MODIFICATION`. |
| **Estados de orden** | `CREATED → CANCELLED`. Cancelación (dueño o admin, solo en `CREATED`) devuelve el stock con actualización condicional/`@Version`; dos cancelaciones concurrentes → una gana, la otra 409. `PAID`/`SHIPPED` fuera de alcance. **Riesgo aceptado:** una orden `CREATED` retiene stock sin expiración (backlog en `docs/go-live.md` §6). |
| **Idempotencia** | `POST /orders` exige `Idempotency-Key` (UUID). Misma clave + mismo cuerpo → replay de la respuesta original (200 + `Idempotent-Replayed: true`); cuerpo distinto → 422; clave en curso → 409 `IDEMPOTENCY_IN_PROGRESS` + `Retry-After: 1`; TTL 24 h y limpieza periódica. Hash sobre el DTO normalizado (items fusionados y ordenados por `productId`). |
| **Límites** | Cantidad por línea 1–99; máximo 50 líneas; productos duplicados se fusionan. |
| **Paginación y orden** | `page` base 0; `size` por defecto 20 y máximo 100; `sort` solo `name`, `price`, `createdAt` (prefijo `-` = descendente); otro valor → 400 `SORT_NOT_ALLOWED`. Respuesta `PageResponse<T>` (§4.1). |
| **Emails** | Normalizados (`trim` + minúsculas) e índice único sobre `lower(email)`. |
| **Fechas** | `Instant`/`timestamptz`, siempre UTC; el frontend formatea según la zona del usuario. |
| **Roles** | El registro público siempre crea rol USER; el rol nunca viene del cliente. |
| **Autenticación** | 5 fallos consecutivos → bloqueo 15 min persistido en `User`; el contador se reinicia con login exitoso; mensajes genéricos; `mustChangePassword` obliga al admin a cambiar la contraseña antes de operar. |
| **Auditoría** | `createdAt`/`updatedAt` en todas las entidades (`AuditableEntity`). |

### 3.3 Datos semilla y primer administrador
- **Local/QA:** migraciones de semilla (admin, usuario normal, ~15 productos con `imageUrl` local) solo con perfil `local`/`qa` (`spring.flyway.locations`). El admin de semilla usa `mustChangePassword=false`.
- **Prod:** sin credenciales por defecto. El primer admin lo crea la Lambda migradora con una contraseña leída de Secrets Manager, `mustChangePassword=true`, y la cambia con `POST /api/auth/change-password` antes de operar.

## 4. Contrato de API

| Método | Ruta | Acceso | Notas |
|---|---|---|---|
| GET | `/.well-known/jwks.json` | Público | Claves RS256 con `kid` (dos activas para rotación) |
| POST | `/api/auth/register` | Público | 201 con access token + cookie de refresh (auto-login); 409 si el email existe; en Prod exige `acceptedPrivacyPolicy=true` |
| POST | `/api/auth/login` | Público | 200 access token + usuario; refresh en cookie httpOnly; 401 genérico (también si está bloqueado) |
| POST | `/api/auth/refresh` | Cookie | 200 access token + usuario; rota el refresh; detecta reutilización; exige `Origin` permitido |
| POST | `/api/auth/logout` | Autenticado | Revoca la familia de refresh; 204 |
| GET | `/api/auth/me` | Autenticado | Perfil: `id`, `name`, `email`, `role`, `mustChangePassword` |
| POST | `/api/auth/change-password` | Autenticado | Exige contraseña actual; limpia `mustChangePassword`; revoca los refresh del usuario |
| PUT | `/api/auth/privacy-consent` | Autenticado | Acepta o revoca el consentimiento (`accepted`); devuelve el perfil actualizado |
| GET | `/api/products` | Público | `name`, `category`, `minPrice`, `maxPrice`, `page`, `size`, `sort`; solo activos; `includeInactive=true` solo ADMIN |
| GET | `/api/products/categories` | Público | Categorías distintas de productos activos |
| GET | `/api/products/{id}` | Público | Solo activos salvo ADMIN |
| POST/PUT/DELETE | `/api/products[/{id}]` | ADMIN | DELETE = baja lógica; `type` inmutable en PUT |
| POST | `/api/orders` | USER | Requiere `Idempotency-Key`; 201 nuevo / 200 replay |
| GET | `/api/orders/me` | USER | Paginado, más recientes primero |
| GET | `/api/orders/{id}` | Dueño o ADMIN | |
| POST | `/api/orders/{id}/cancel` | Dueño o ADMIN | Devuelve stock; 409 si ya no está `CREATED` |

Convenciones: prefijo `/api`; JSON camelCase; fechas ISO-8601 UTC; dinero como número JSON con escala ≤2; errores `ProblemDetail` (RFC 7807) con `code`, `correlationId` y `errors[]`; paginación `page/size/sort` con `PageResponse<T>`; versionado por OpenAPI (cambios incompatibles → `/api/v2`). Este apartado y §4.1 son el contrato normativo; springdoc genera la especificación.

### 4.1 DTOs, errores e idempotencia

**Autenticación**

`POST /api/auth/login` → 200

```json
{
  "accessToken": "<jwt>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": { "id": 42, "name": "Ada", "email": "ada@example.com", "role": "USER", "mustChangePassword": false, "privacyConsent": true }
}
```

- `POST /api/auth/register` devuelve el mismo cuerpo con 201 (auto-login). En Prod exige `acceptedPrivacyPolicy=true`; en local/QA es opcional.
- `POST /api/auth/refresh` devuelve `accessToken`, `expiresIn` y `user` (nunca el refresh token).
- Requests: `RegisterRequest {name, email, password, acceptedPrivacyPolicy?}`, `LoginRequest {email, password}`, `ChangePasswordRequest {currentPassword, newPassword}`, `PrivacyConsentRequest {accepted}`.
- Validación: nombre 2–100, email válido ≤254, contraseña 10–72 (límite BCrypt); email normalizado.

**Productos**

- `ProductRequest {name, description, price, category, stock, type, weightKg?, downloadUrl?, imageUrl?, active?}`. `price>0` con escala ≤2 y `stock≥0`; `type=PHYSICAL` exige `weightKg>0` y prohíbe `downloadUrl`; `type=DIGITAL` exige `downloadUrl` `https://`. En `PUT` el `type` debe coincidir con el actual (400 `PRODUCT_TYPE_IMMUTABLE`); `active` por defecto `true`.
- `ProductResponse {id, name, description, price, currency, category, stock, type, weightKg?, downloadUrl?, imageUrl?, active, version, createdAt, updatedAt}`; `currency` es de solo lectura y sale de `app.currency`.
- `GET /api/products/categories` → `["electronics", "books", …]`.

**Órdenes**

- `CreateOrderRequest {items: [{productId, quantity}]}`; los duplicados se fusionan antes de validar 1–99 y máximo 50 líneas.
- `OrderResponse {id, status, total, currency, createdAt, items: [{productId, productName, quantity, unitPrice, subtotal}]}`.
- `POST /api/orders` → 201 la primera vez; replay con misma clave y cuerpo → 200 + `Idempotent-Replayed: true`; cuerpo distinto → 422 `IDEMPOTENCY_CONFLICT`; original en curso → 409 `IDEMPOTENCY_IN_PROGRESS` + `Retry-After: 1`.

**Paginación**

```json
{ "items": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0 }
```

`size` máximo 100; `sort` acepta solo `name`, `price`, `createdAt` (prefijo `-` para descendente); otro valor → 400 `SORT_NOT_ALLOWED`.

**Errores (`ProblemDetail`)**

Extensión estable además de `title/detail/status`:

```json
{
  "type": "https://errors.blossom.local/insufficient-stock",
  "title": "Insufficient stock",
  "status": 409,
  "code": "INSUFFICIENT_STOCK",
  "correlationId": "c0ffee00-1111-4222-8333-444455556666",
  "errors": [{ "field": "items[0].quantity", "message": "Requested 5, available 2" }],
  "conflicts": [{ "productId": 7, "requested": 5, "available": 2 }]
}
```

| `code` | HTTP | Cuándo |
|---|---|---|
| `VALIDATION_ERROR` / `MALFORMED_REQUEST` | 400 | DTO inválido o JSON ilegible |
| `SORT_NOT_ALLOWED` / `PRODUCT_TYPE_IMMUTABLE` | 400 | Parámetro o cambio de tipo no permitido |
| `IDEMPOTENCY_KEY_REQUIRED` | 400 | Falta la cabecera en `POST /orders` |
| `INVALID_CREDENTIALS` | 401 | Credenciales incorrectas **o cuenta bloqueada** (genérico) |
| `TOKEN_EXPIRED` / `INVALID_TOKEN` | 401 | Access token inválido o expirado |
| `INVALID_REFRESH_TOKEN` / `REFRESH_TOKEN_REUSED` | 401 | Refresh inválido, revocado o reutilizado |
| `FORBIDDEN` | 403 | Sin rol o sin propiedad del recurso |
| `PRODUCT_NOT_FOUND` / `ORDER_NOT_FOUND` | 404 | Recurso inexistente o no visible |
| `EMAIL_ALREADY_EXISTS` | 409 | Registro duplicado |
| `PRODUCT_INACTIVE` / `INSUFFICIENT_STOCK` / `CONCURRENT_MODIFICATION` / `ORDER_NOT_CANCELLABLE` | 409 | Reglas de negocio/concurrencia |
| `IDEMPOTENCY_IN_PROGRESS` | 409 | La misma clave sigue procesándose (`Retry-After: 1`) |
| `IDEMPOTENCY_CONFLICT` | 422 | Misma clave, cuerpo distinto |
| `INTERNAL_ERROR` | 500 | Fallo inesperado (sin detalles internos) |

Los errores por campo van en `errors[]`; los conflictos de stock, en `conflicts[]`. Todos incluyen `correlationId` (§9).

## 5. Backend

**Decisión:** monolito modular con paquetes por funcionalidad y capas clásicas dentro de cada módulo (controller → service → repository), con fronteras verificadas por ArchUnit (ADR-002 en `docs/architecture.md`).

```
com.blossom.shop
├── auth/        AuthController, AuthService, JwtService, RefreshTokenService, dto/
├── user/        User, Role, UserRepository, UserService, UserApi
├── catalog/     Product, PhysicalProduct, DigitalProduct, ProductRepository,
│                ProductSpecifications, ProductController, ProductService,
│                ProductApi (fachada pública), dto/, ProductMapper
├── orders/      Order, OrderItem, OrderStatus, OrderRepository, IdempotencyKey*,
│                OrderController, OrderService, dto/, OrderMapper
├── shared/      security/, error/ (GlobalExceptionHandler), config/, persistence/
└── resources/   application-{local,qa,prod}.yml, db/migration, db/seed
```

| Capa | Responsabilidad | Regla |
|---|---|---|
| Controller | HTTP, `@Valid`, códigos de estado | Sin lógica; solo DTOs |
| Service | Reglas de negocio y `@Transactional` | No usa repositorios de otros módulos |
| Repository | Acceso a datos (JPA + Specifications) | Sin reglas de negocio |
| Entity | Modelo e invariantes | Nunca expuesta por la API |
| Mapper | Entidad ↔ DTO (MapStruct) | Sin reflexión en runtime |

**Fronteras:** `orders` consume `catalog.ProductApi` (`findForOrder`, `reserveStock`, `releaseStock`) y `user.UserApi`, nunca sus repositorios. Dependencias en un solo sentido: `orders → catalog`, `orders → user`.

**Flujo de `POST /api/orders`**
1. Controller valida el DTO y toma el usuario del JWT.
2. Verifica `Idempotency-Key`: mismo hash → replay 200; cuerpo distinto → 422; en curso → 409.
3. `OrderService` abre la transacción y obtiene productos vía `ProductApi`; valida activos y límites.
4. Reserva stock con bloqueo optimista (`@Version`); conflicto → un reintento y, si persiste, 409.
5. Crea `Order` + `OrderItem` con el precio vigente y calcula el total.
6. Persiste, registra la clave de idempotencia y devuelve 201.
7. Cualquier fallo revierte todo (incluido el stock).

**Transversales**
- Seguridad stateless, `@PreAuthorize`, *deny by default*.
- Errores: `@RestControllerAdvice` → `ProblemDetail`.
- Búsqueda: `JpaSpecificationExecutor` (`ILIKE '%…%'`, categoría, rango de precio); extensión `pg_trgm` y índice GIN sobre `lower(name)` (un btree no sirve para comodín inicial), índices en `category` y `price`; `sort` por lista blanca y `size` ≤100.
- Limpieza diaria de `IdempotencyKey` expiradas (o borrado perezoso); las claves expiradas se ignoran y se reemplazan.
- Bloqueo temporal de login persistido en `User`, válido entre instancias Lambda.
- JPA: `open-in-view=false`, `LAZY` por defecto, `@EntityGraph`/`JOIN FETCH` contra N+1, `ddl-auto=validate`.
- Configuración tipada con `@ConfigurationProperties`; secretos solo por variables de entorno; `Clock` inyectado para pruebas.
- Arranque en Lambda: MapStruct, escaneo mínimo; medir antes de optimizar.

## 6. Seguridad

**Sesión y tokens**
- Access token: 15 min, en memoria del cliente. Claims: `iss`, `aud`, `sub` (id numérico), `role`, `mustChangePassword`, `iat`, `exp`, `jti`; validación con tolerancia de reloj de 60 s.
- Refresh token: cookie httpOnly, `Secure`, `SameSite=Strict`, `Path=/api/auth`, rotativo, guardado hasheado; reutilización → revoca la familia (`familyId`). En local `Secure=false`; en QA/Prod `Secure=true`.
- Clave RS256 en Secrets Manager; JWT con `kid` y `GET /.well-known/jwks.json` con dos claves activas para rotación sin corte. En local las claves se generan con `scripts/generate-dev-keys.sh`, se montan y nunca se commitean.
- El `JwtDecoder` se construye con las claves públicas de configuración/Secrets Manager (sin llamada HTTP al propio endpoint durante el arranque).
- Cambio de contraseña: exige la actual, limpia `mustChangePassword` y revoca la familia de refresh.
- CSRF: `/api/auth/refresh` exige `SameSite=Strict` y `Origin` dentro de la lista permitida; con cookie presente se rechaza una petición sin `Origin` (403).
- Rate limiting en `/auth/*` y ZAP son controles de plataforma (`docs/go-live.md`).

**OWASP Top 10 (2021)**

| Riesgo | Control |
|---|---|
| A01 Access Control | `@PreAuthorize`, verificación de propiedad (IDOR), deny-by-default |
| A02 Cryptographic Failures | BCrypt ≥12, TLS extremo a extremo, secretos en Secrets Manager |
| A03 Injection | Consultas parametrizadas, Bean Validation, sin SQL concatenado |
| A04 Insecure Design | Rate limit en WAF (plataforma), bloqueo persistido, precio/total en servidor, idempotencia |
| A05 Misconfiguration | Headers de seguridad, CORS por entorno, Actuator limitado, sin stack traces, Swagger off en Prod |
| A06 Vulnerable Components | Dependabot, Dependency-Check, Trivy |
| A07 Auth Failures | Mensajes genéricos, contraseña ≥10, rotación de refresh, bloqueo temporal |
| A08 Integrity Failures | Artefactos versionados/por digest, lockfiles, aprobación de Prod, OIDC sin llaves |
| A09 Logging Failures | Logs JSON con `correlationId`, auditoría de login/órdenes, nunca contraseñas ni tokens |
| A10 SSRF | Sin llamadas salientes por URL de usuario; validar `downloadUrl` si se usa |

## 7. Frontend

Feature-based; **RTK Query** para estado de servidor (productos, órdenes) y **slices** solo para estado de cliente (auth, carrito). Los filtros viven en la URL.

```
src/
├── app/                 store.ts, router.tsx, providers, theme.ts
├── features/
│   ├── auth/            authSlice, authApi, LoginForm, RegisterForm, ProtectedRoute
│   ├── products/        productsApi, ProductList, ProductFilters, ProductCard, ProductDetail
│   ├── cart/            cartSlice, CartPage, CartItemRow, checkout
│   └── orders/          ordersApi, OrderHistory, OrderRow
├── shared/
│   ├── api/             baseQuery (auth + refresh), errorMapper (ProblemDetail)
│   ├── components/      PageLoader, ErrorState, EmptyState, ErrorBoundary, Layout
│   ├── hooks/           useDebounce, useUrlFilters
│   ├── analytics/       Wrapper de Mixpanel, eventos tipados, ConsentBanner
│   └── utils/           money, dates, validation schemas (Zod)
└── pages/               LoginPage, RegisterPage, ProductsPage, ProductPage, CartPage, OrdersPage
```

| Ruta | Acceso |
|---|---|
| `/login`, `/register` | Público (redirige si ya hay sesión) |
| `/` (listado con filtros) | Público |
| `/products/:id` | Público |
| `/cart` | Público; checkout exige login |
| `/orders` | Protegida |
| `*` | 404 |

**Sesión y cliente HTTP**
1. Al cargar: `bootstrapping` → `/auth/refresh` para restaurar sesión silenciosamente.
2. Access token solo en memoria (Redux); nunca en localStorage.
3. `baseQuery`: añade `Authorization`; ante 401 ejecuta **un único refresh en vuelo** (mutex) y reintenta una vez; si falla, logout y redirección.
4. Errores `ProblemDetail` → mensajes y errores por campo.
5. Cada petición lleva `X-Correlation-Id` (UUID); ante error la UI muestra la referencia copiable.
6. Local: el proxy de Vite sirve `/api` en el mismo origen; si se llama directo, CORS permite `http://localhost:5173`, credenciales y expone `X-Correlation-Id`.

**Carrito**
- `cartSlice` en localStorage (clave versionada); el precio mostrado es informativo, el servidor recalcula.
- Al iniciar sesión el carrito anónimo pasa a `cart:v1:<userId>`; al cerrar sesión se vuelve a la clave anónima, sin mezclar carritos.
- Checkout: genera un `Idempotency-Key` por intento y lo conserva hasta el éxito; tras el éxito vacía el carrito y redirige al historial; error de stock → indica producto y permite ajustar cantidades.

**Formularios y UX**
- React Hook Form + Zod: email normalizado, contraseña ≥10 con confirmación, longitudes máximas, mensajes claros.
- Patrón uniforme de carga (skeletons), error (mensaje + reintentar), vacío y éxito; `ErrorBoundary` global.
- Filtros con debounce (300 ms), paginación y estado conservado al volver del detalle.
- Accesibilidad: labels asociadas, `aria-live` para errores, foco gestionado, navegación por teclado.
- Responsive con breakpoints de MUI; tabla de historial que colapsa a tarjetas; rutas con lazy loading; imágenes del mismo dominio o placeholders.

**Seguridad**
- La validación del cliente es UX; la seguridad real está en el backend.
- XSS: escape por defecto de React; `dangerouslySetInnerHTML` prohibido por ESLint.
- Tokens: acceso en memoria, refresh en cookie httpOnly; sin secretos en `VITE_*`.
- CSP estricta en scripts (`script-src 'self'`, sin `unsafe-inline`/`unsafe-eval`); `style-src 'self' 'unsafe-inline'` por Emotion/MUI; `img-src 'self' data:`; `connect-src 'self'` (o host regional de Mixpanel).
- CSRF: refresh con `SameSite=Strict` + verificación de `Origin`; open redirect: solo rutas internas de lista blanca.
- Contraseñas jamás en logs ni estado persistido; `npm audit` y Dependabot en CI.

## 8. Pruebas

| Nivel | Qué cubre | Herramientas |
|---|---|---|
| Unitarias backend | Services, reglas de dominio | JUnit 5, Mockito |
| Slice repositorio | Specifications, herencia, constraints | `@DataJpaTest` + Testcontainers |
| Slice web | Controllers, validación, seguridad | `@WebMvcTest`, MockMvc, `spring-security-test` |
| Integración | Flujos completos (registro → orden → historial) | `@SpringBootTest` + Testcontainers |
| Concurrencia | Stock, doble cancelación e idempotencia concurrente | JUnit + Testcontainers + `ExecutorService` |
| Arquitectura | Fronteras de módulos | ArchUnit |
| Frontend | Reducers, componentes, formularios | Vitest, RTL, MSW |
| E2E | Flujo del usuario sobre el stack real | Playwright |
| Carga básica | Cold starts, conexiones RDS, throttling | k6 / Artillery (QA) |

**Podman y Testcontainers:** Testcontainers apunta al socket de Podman (`DOCKER_HOST=unix://$XDG_RUNTIME_DIR/podman/podman.sock`); con Podman rootless, `TESTCONTAINERS_RYUK_DISABLED=true` y limpieza propia de contenedores. Validar en el primer test de repositorio.

**Playwright**
- Escenarios: (1) registro → login → logout; (2) listado y búsqueda con filtros; (3) detalle → carrito → quitar; (4) checkout → orden → historial; (5) rutas protegidas y validaciones; (6) USER sin acceso a acciones de ADMIN; (7) doble envío de checkout produce una sola orden. El escenario (6) usa el cliente `request` de Playwright contra la API (no hay UI de administración).
- Page Objects, selectores por rol/`data-testid`, datos por API, usuario único por test, trace/video en fallo (siempre en modo demo).
- Ejecución: local con Podman Compose; CI contra entorno efímero; QA tras cada despliegue; Prod solo *smoke* de lectura.
- Los videos generados sirven como demo del entregable.

**Cobertura:** JaCoCo ≥80 % de líneas como gate; rama informativa; se excluyen `*MapperImpl` generados y configuración sin lógica.

## 9. Observabilidad

Cabecera elegida: **`X-Correlation-Id`**. Complementa a `traceparent` (OpenTelemetry/X-Ray), `x-amz-cf-id`, `requestId`/`awsRequestId` y `Idempotency-Key` (semántica de negocio, no observabilidad). Detalle operativo en `docs/operations.md`.

**Frontend**
- `crypto.randomUUID()` por petición en el `baseQuery` (`prepareHeaders`); flujos multi-paso reutilizan el id del intento.
- Si la respuesta trae `X-Correlation-Id`, ese valor es la fuente de verdad.
- `ErrorState`, mensajes de error y `ErrorBoundary` muestran "Referencia: `<id>`" con botón de copiar.
- El id es un UUID aleatorio: sin datos del usuario, sin función de autorización. MSW/RTL y Playwright verifican envío y eco.

**Backend**
- `CorrelationIdFilter` con máxima precedencia (antes de Spring Security) para correlacionar también 401/403:
  1. Lee `X-Correlation-Id`; si falta o no cumple `^[A-Za-z0-9._-]{8,64}$`, genera un UUID (evita *log injection*).
  2. Lo guarda en MDC (`correlationId`), junto con `traceId`, `awsRequestId` y, tras autenticar, `userId` numérico (nunca el email).
  3. Lo devuelve en la cabecera de respuesta.
  4. Limpia el MDC en `finally`.
- `GlobalExceptionHandler` añade `correlationId` a cada `ProblemDetail`.
- Log de acceso: una línea por petición (método, ruta con plantilla, estado, `durationMs`), sin cuerpos ni cabeceras sensibles.
- Llamadas salientes futuras: propagar `X-Correlation-Id` y `traceparent`; en SQS/SNS, como atributo.
- SnapStart: los identificadores se generan por petición, nunca durante la inicialización.

**Formato de logs (JSON a stdout)**

```json
{
  "timestamp": "2026-12-11T15:04:05.123Z",
  "level": "INFO",
  "service": "shop-api",
  "env": "qa",
  "version": "1.4.2",
  "correlationId": "c0ffee00-1111-4222-8333-444455556666",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "awsRequestId": "6f1d...",
  "userId": 42,
  "method": "POST",
  "path": "/api/orders",
  "status": 201,
  "durationMs": 87,
  "message": "request completed"
}
```

- Nunca registrar contraseñas, tokens, cookies, cuerpos completos, emails ni otros datos personales.
- Niveles: `INFO` (flujo normal), `WARN` (regla de negocio rechazada), `ERROR` (fallo inesperado con stack trace solo en el log).
- Mismo formato en local, QA y Prod.

## 10. CI

| Pipeline | Disparador | Etapas |
|---|---|---|
| CI backend | PR | build → tests → JaCoCo ≥80 % → ArchUnit → SAST (CodeQL/Semgrep) → Dependency-Check |
| CI frontend | PR | lint → typecheck → tests RTL → build → `npm audit` |
| E2E (PR) | PR | Podman Compose efímero → Playwright → artefactos |

CI usa Podman para build y E2E (instalado en el job); no se requieren comandos de Docker. Los pipelines de despliegue (Build & Package, QA, Prod, canary, infra) están en `docs/go-live.md` §1.

## 11. Estrategia, cronograma y entregables

**Estrategia: incrementos verticales.** Cada incremento deja la app ejecutable y se cierra con su checkpoint y sus commits por tipo.

| Incremento | Contenido | Checkpoint |
|---|---|---|
| 0 | `git init`, Maven/Flyway, Podman Compose, `/actuator/health`, shell React, CI base | `podman compose up` sirve frontend y health; tipos del contrato compilan |
| 1 | Auth backend + UI (registro, login, refresh, `/me`, logout) | Registro → login → recarga mantiene sesión; 401 con `correlationId` |
| 2 | Catálogo backend + UI (herencia, seed, CRUD, búsqueda, filtros) | 15 productos; filtros en URL; CRUD admin por Swagger |
| 3 | Órdenes backend + UI (idempotencia, stock, historial, cancelación, carrito) | Doble clic = una orden; cancelar devuelve stock; tests de concurrencia |
| 4 | Hardening (refresh reuse, lockout, change-password, headers/CSP, ArchUnit) | `mvn verify` verde con ≥80 % de cobertura |
| 5 | E2E, demo, README y teoría | E2E verde desde un clon limpio; demo grabada |

**Cronograma**

| Fase | Contenido | Estimación |
|---|---|---|
| **0** | Cerrar §13, verificar Podman, `docs/architecture.md`, costos, spikes SnapStart/RDS Proxy/`pg_trgm` | 0,5–1 día |
| **1** | Incrementos 0–2 (día 1) e incrementos 3–5 (día 2) | 2 días |
| **2 – Plataforma** | Terraform (red, RDS, Lambda, API Gateway, S3/CloudFront/WAF, secretos, alarmas) | ~1 día |
| **3 – Pipelines** | CI, deploy QA/Prod, canary, escaneos, ZAP, prueba de carga | ~1 día |
| **4 – Hardening** | Bloque C (`docs/go-live.md`) y simulacros | 1–2 días |
| **5 – Opcional** | PoC Fargate/EKS (módulo `compute` alterno) | 1–2 días |

**Commits por paso**
- `git init` en el Incremento 0; `.gitignore` antes del primer commit.
- Al cerrar cada incremento, commits separados por tipo: `feat` (código funcional), `test` (pruebas), `chore` (configuración, CI, migraciones, documentación), `refactor`/`style` si aplican. Nunca un commit único con todo el incremento.
- Prefijos permitidos: `feat|chore|style|refactor|test`; documentación y configuración usan `chore`.
- Sin trailers `Co-Authored-By`; un commit por grupo lógico, no por archivo si el grupo es coherente.
- No se pasa al siguiente incremento con el árbol sucio o tests rojos.

Ejemplo de cierre del Incremento 2:

```text
feat: add product search filters
test: cover product specifications and pagination
chore: add product seed data and update README
```

Si falta tiempo en la Fase 1, el orden de recorte es: Playwright → tests frontend → rate limiting (plataforma) → ArchUnit → Swagger. **Nunca** se recorta: relaciones/herencia, seguridad JWT, flujo de orden, ≥80 % de cobertura, README y demo.

**Entregables**
- [ ] Repositorio Git con backend y frontend (commits convencionales).
- [ ] README: ejecución local, variables de entorno, endpoints (Swagger + tabla), decisiones de diseño y desafíos.
- [ ] Tests backend (≥80 %) y frontend (Should) con reporte de cobertura.
- [ ] Demo (video o capturas): registro/login → listado y búsqueda → orden → historial.
- [ ] ``; extras: Podman, Swagger, tests frontend, responsive.







**Riesgos**

| Riesgo | Mitigación |
|---|---|
| No llegar al 80 % de cobertura | Tests junto a cada feature; gate JaCoCo desde el día 1 |
| Condiciones de carrera en stock | `@Version` + transacción + test concurrente |
| Órdenes duplicadas | `Idempotency-Key` y test E2E |
| Tiempo insuficiente | MoSCoW (§0) y orden de recorte |
| SnapStart/Hikari inestable | Spike temprano con CRaC y validación de conexiones |
| Costos de red en VPC | Estimación previa y alarmas de presupuesto |
| Deriva entre código y plan | Este documento es la fuente del Bloque A; cambios vía PR |

## 12. Definition of Done

**Backend y dominio**
- [ ] Entidades y relaciones (User, Product con herencia, Order, OrderItem) verificadas por test.
- [ ] Esquema solo por Flyway; `ddl-auto=validate`.
- [ ] CRUD de productos ADMIN; baja lógica; búsqueda combinable y paginada; categorías; `minPrice>maxPrice` → 400; `sort` por lista blanca y `size` máximo.
- [ ] Registro con email único; login genérico; rol nunca asignable por el cliente; refresh rotativo con familia; bloqueo tras 5 fallos; `mustChangePassword`.
- [ ] Orden: ≥1 producto, 1–99, máximo 50 líneas, duplicados fusionados, stock atómico, total en servidor, idempotencia 201/200/422/409.
- [ ] Cancelación devuelve stock; dos cancelaciones concurrentes no lo duplican; historial propio descendente; acceso ajeno → 403/404.
- [ ] Errores uniformes `ProblemDetail` con `code`, `correlationId` y `errors[]`.
- [ ] Ningún controlador expone entidades; ArchUnit verde.
- [ ] Swagger UI con esquema Bearer en local/QA.

**Seguridad**
- [ ] Tests de IDOR, mass assignment (`role`, `total`, `unitPrice`) y token ausente/inválido/expirado.
- [ ] Reutilización de refresh revoca la familia; cambio de contraseña revoca los refresh.
- [ ] Bloqueo temporal y `mustChangePassword` cubiertos por tests.
- [ ] Headers de seguridad (`X-Content-Type-Options`, `frame-ancestors`, `Referrer-Policy`, HSTS), CSP y CSRF verificados; Actuator limitado; Swagger off en Prod.
- [ ] Dependency-Check/Trivy sin críticas/altas sin resolver.
- [ ] Sin contraseñas, tokens ni PII en logs; rate limit y ZAP se validan en plataforma.

**Frontend**
- [ ] Pantallas: login, registro, listado con filtros, detalle, carrito e historial.
- [ ] Rutas protegidas; sesión restaurada al recargar; logout limpia todo.
- [ ] Carga, error y vacío en todas las llamadas; `ErrorBoundary`; referencia de correlación copiable.
- [ ] Validaciones de login y registro con mensajes claros.
- [ ] Checkout idempotente; error de stock indica producto y permite ajustar.
- [ ] Carrito anónimo conservado por usuario; consentimiento visible y revocable.
- [ ] Responsive en móvil, tablet y escritorio; accesibilidad (labels, `aria-live`, foco, teclado).
- [ ] Sin `localStorage` para tokens; ESLint contra `dangerouslySetInnerHTML`.
- [ ] Tests RTL de formularios, carrito, lista y rutas protegidas.
- [ ] Analítica solo con consentimiento y sin PII.

**Pruebas y calidad**
- [ ] JaCoCo ≥80 % de líneas (excluye `*MapperImpl`); rama informativa.
- [ ] Suite E2E verde en CI y tras desplegar a QA, con reportes/traces como artefactos.
- [ ] Tests de concurrencia de stock, cancelación e idempotencia.
- [ ] Video/capturas del flujo completo en `docs/demo`.
- [ ] E2E verifica que se envía `X-Correlation-Id` y que la respuesta lo devuelve.

**Observabilidad**
- [ ] El frontend envía `X-Correlation-Id` en el 100 % de las llamadas a `/api`.
- [ ] El filtro acepta un id válido, genera uno si falta y reemplaza uno inválido (saltos de línea, longitud excesiva).
- [ ] El id aparece en logs, cabecera de respuesta y cada `ProblemDetail`; los 401/403 también lo llevan.
- [ ] El MDC se limpia al terminar la petición.
- [ ] La UI muestra la referencia en errores y permite copiarla.
- [ ] Logs JSON con los campos de §9 y sin PII.
- [ ] CloudFront y API Gateway reenvían/registran la cabecera (plataforma).

**Entrega**
- [ ] `podman compose up -d --build` (o `podman-compose up -d --build`) levanta todo desde un clon limpio.
- [ ] `mvn verify` pasa con cobertura ≥80 %.
- [ ] Flujo completo demostrado extremo a extremo y E2E verde.
- [ ] README, ``, demo y commits convencionales.
- [ ] Sin secretos en el repositorio.

## 13. Decisiones de negocio pendientes

No bloquean el Bloque A; sí el go-live.

| Tema | Decisión pendiente | Cuándo debe cerrarse |
|---|---|---|
| Dominio y TLS | Dominio propio, certificado ACM en `us-east-1` y hosted zone en Route 53 | Antes de desplegar Prod |
| Cuentas y presupuesto | Crear cuentas AWS separadas y asignar presupuesto por entorno | Antes de aplicar Terraform |
| Costos | Estimación AWS + Datadog + Mixpanel aprobada | Antes del go-live |
| Continuidad | RPO/RTO definitivos y retención de backups/logs (30/90 días propuestos) | Antes del go-live |
| Privacidad | Política de tratamiento y revisión de la Ley 1581 | Antes de abrir registro en Prod |
| Analítica | Región/residencia de Mixpanel y proxy | Antes de habilitar analítica en Prod |
| Catálogo | Imágenes, categorías y contenido reales | Antes de Prod (la demo usa la semilla) |

**Documentos de soporte:** `docs/architecture.md` (AWS, escalabilidad, ADRs), `docs/operations.md` (CloudWatch, Datadog, Mixpanel, runbook), `docs/go-live.md` (pipelines de despliegue, Bloque C).
