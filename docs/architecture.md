# Arquitectura de plataforma y decisiones

> Documento de soporte del plan de ejecución (`../plan.md`, v5.3).
> Fuente para AWS serverless, escalabilidad y ADRs. El contrato funcional del challenge no se repite aquí.
> Implementación Block B: `infra/` contiene el andamiaje Terraform validado; no se ha aplicado ni creado ningún recurso AWS.

## 1. ADRs

### ADR-001 – Cómputo serverless (Lambda)
Contexto: tráfico bajo y variable, equipo reducido, bajo costo.

| | Lambda (elegida) | ECS Fargate | EKS |
|---|---|---|---|
| Costo con poco tráfico | Muy bajo | Medio | Alto |
| Cold starts | Sí, mitigables | No | No |
| Operación | Baja | Media-baja | Alta |
| Encaje Spring/JPA | Aceptable (contenedor + control de conexiones; SnapStart futuro) | Natural | Natural |

Consecuencias: el costo fijo queda dominado por RDS; hay que gestionar conexiones y cold starts. Costos a validar con la calculadora de AWS. Revisión al cumplirse un disparador de §3.3.

### ADR-002 – Monolito modular
**Decisión:** monolito modular con paquetes por funcionalidad y capas clásicas dentro de cada módulo (controller → service → repository), con enfoque hexagonal ligero solo en las fronteras entre módulos.

**Razones:** tamaño del problema, encaje con una única Lambda y camino de extracción de servicios sin reescritura.

**Alternativas descartadas:**

| Alternativa | Motivo | Cuándo reconsiderar |
|---|---|---|
| Capas planas globales | Mezcla dominios | No recomendable |
| Hexagonal/Clean completa | Exceso de adaptación | Lógica compleja o múltiples adaptadores |
| DDD táctico completo | Exceso para 3 entidades | Reglas complejas (promos, pagos) |
| CQRS / Event Sourcing | Sin necesidad | Cargas de lectura/escritura muy distintas |
| Microservicios | Costo operativo | Equipos/escala independientes (§3) |

**Consecuencias:** las reglas de dependencia se verifican con ArchUnit; los módulos pueden extraerse sin reescritura.

### ADR-003 – JWT propio (RS256) en lugar de OAuth2/OIDC propio
Montar un Authorization Server es overengineering (una sola app propia, sin terceros). Se emite un **JWT propio RS256** validado con `oauth2-resource-server` (`iss`, `aud`, `exp`). Evolución documentada: delegar a **Amazon Cognito** (OIDC) cambiando el `issuer-uri`.

### ADR-004 – Herencia `SINGLE_TABLE` en Product
Consultas simples y rápidas; migrar a `JOINED` si las subclases divergen mucho.

### ADR-005 – SPA con RTK Query + slices
SPA React + TypeScript organizada por funcionalidad. **RTK Query** para estado de servidor (productos, órdenes) y **slices de Redux** solo para estado de cliente (auth, carrito). Los filtros viven en la URL (fuente de verdad, enlazable).

## 2. AWS serverless (QA/Prod)

### 2.1 Diagrama

```mermaid
flowchart TB
  U[Usuario] --> R53[Route 53]
  R53 --> CF["CloudFront + WAF<br/>rate limit y reglas gestionadas"]
  CF -->|"/* estático"| S3[("S3 privado<br/>React build, OAC")]
  CF -->|"/api/*"| APIGW["API Gateway HTTP API"]

  subgraph VPC["VPC - subnets privadas"]
    APIGW --> LAMBDA["Lambda Java 21<br/>Spring Boot + Web Adapter<br/>imagen ECR"]
    LAMBDA --> RDS[("RDS PostgreSQL<br/>QA: single-AZ<br/>Prod: Multi-AZ + RDS Proxy")]
    MIG["Lambda migradora<br/>Flyway"] --> RDS
  end

  LAMBDA -.-> SM["Secrets Manager<br/>vía VPC endpoint"]
  U -.->|"eventos de producto"| MP["Mixpanel<br/>analítica de eventos del frontend"]
  LAMBDA -.->|"logs + trazas"| CW["CloudWatch<br/>Logs + Tracing (X-Ray / ADOT)"]
  CW -.->|"métricas AWS"| DD["Datadog<br/>monitoreo, dashboards, SLOs"]
  LAMBDA -.->|"extensión: métricas"| DD
  DD -.->|"alertas"| ONCALL["Slack / email / on-call"]
  ECR[("ECR<br/>imagen OCI (Podman)<br/>siempre construida")] -.-> FUTURO["Futuro: ECS Fargate / EKS"]
```

Versión renderizada: [PNG](diagrams/blossom-aws-architecture.png) · [PNG oscuro](diagrams/blossom-aws-architecture-dark.png) · [HTML autocontenido](diagrams/blossom-aws-architecture.html)

### 2.2 Decisiones

- **Frontend:** S3 privado + CloudFront (OAC). `/api/*` va a API Gateway como segundo origen: mismo dominio, sin CORS en Prod y cookies first-party.
- **Cómputo:** una Lambda con Spring Boot completo usando **Lambda Web Adapter**; el código sigue siendo una app web normal.
- **Empaquetado (implementado):** imagen OCI en ECR sobre Java 21 + **Lambda Web Adapter**, construida con Podman; simplifica el runtime y evita el zip con capas. El zip gestionado + SnapStart queda como optimización futura a validar.
- **API Gateway:** HTTP API; el JWT se valida **en la aplicación** (no en un authorizer) para no atar la seguridad a la plataforma.
- **WAF (CloudFront):** reglas gestionadas + rate limit por IP.
- **Base de datos:** RDS PostgreSQL en subnets aisladas, cifrada con KMS, backups automáticos. QA `t4g.micro` single-AZ sin Proxy; Prod Multi-AZ + RDS Proxy.
- **Conexiones:** HikariCP con 1–2 conexiones por instancia y *reserved concurrency* calculada contra `max_connections`.
- **Secretos y red:** Lambda en VPC; Secrets Manager por VPC endpoint (costo fijo por AZ) o carga en cold start con caché (se compara en el ADR-001).
- **Migraciones:** objetivo: Lambda migradora invocada por el pipeline antes de publicar; cambios *expand/contract*. La implementación inicial de `infra/` deja que Flyway corra al arrancar la Lambda; el migrador separado sigue pendiente.
- **Jobs programados (pendiente):** `@Scheduled` solo se usa en local/QA con contenedores permanentes. En Lambda, la limpieza de `idempotency_keys` y `refresh_tokens` debe ejecutarse desde **EventBridge Scheduler** hacia una Lambda de limpieza dedicada (o un endpoint interno autenticado con IAM), nunca confiando en el scheduler del runtime. Requiere extraer la lógica de limpieza a servicios invocables, dejar el scheduler in-process desactivado en Lambda (`APP_SCHEDULING_ENABLED=false` ya configurado en Terraform) y añadir regla EventBridge, IAM de mínimo privilegio, alarma y DLQ.
- **Observabilidad:** logs JSON con `correlationId` (ver `operations.md`), trazas en CloudWatch (X-Ray/ADOT), **monitoreo en Datadog** (métricas, SLOs, monitores) y **analítica de producto en Mixpanel**; alarmas (5xx, throttles, p95, conexiones, CPU RDS, fallos de migración).
- **IaC:** Terraform con módulos `network`, `database`, `compute`, `edge`, `iam-oidc`, `observability`; estado remoto en S3 cifrado y versionado con bloqueo (S3 nativo o DynamoDB), creado por `infra/bootstrap` (bucket y tabla con `prevent_destroy`, fuera del ciclo de vida normal).
- **Entornos:** QA y Prod aislados en cuentas separadas, con nombres y etiquetas por entorno.
- **Dominio:** el challenge usa el dominio por defecto de CloudFront (sin Route 53); Prod exige dominio propio con certificado ACM en `us-east-1` y registro en Route 53.

### 2.3 Spikes tempranos

| Tema | Riesgo | Acción |
|---|---|---|
| **SnapStart + Hikari/Hibernate** | Al restaurar el snapshot las conexiones del pool pueden estar obsoletas | Hooks de CRaC (cerrar/revalidar el pool en `beforeCheckpoint`/`afterRestore`), `keepaliveTime`, `maxLifetime` y validación de conexión; no abrir conexiones durante la inicialización. Spike de ~2 h. |
| **RDS Proxy + JDBC** | *Pinning* de conexiones (p. ej. por *prepared statements* del servidor) que anula el beneficio | Medir `DatabaseConnectionsCurrentlySessionPinned`; valorar `prepareThreshold=0`; no asumir mejora sin medir. |
| **CloudFront y `/api/*`** | Cachear o filtrar cookies/Authorization rompe el refresh | Behavior `/api/*` con política de caché **deshabilitada** y *origin request policy* que reenvía cookies, `Authorization`, `X-Correlation-Id` y `traceparent`. |
| **Fallback de la SPA** | Las *custom error responses* de CloudFront son **globales** y enmascararían 403/404 de la API | Usar una **CloudFront Function** en el behavior por defecto que reescriba rutas sin extensión a `/index.html`; sin custom error responses globales. |
| **Caché de assets** | Versiones viejas tras un deploy | `/assets/*` con hash y `immutable` (1 año); `index.html` sin caché; invalidar solo `/index.html` en cada deploy. |
| **Lambda en VPC** | Endpoints/NAT pueden costar más que el cómputo | Estimar con la calculadora de AWS antes de aprobar. |
| **Bootstrap de Terraform** | Dependencia circular del estado remoto | Aplicar `infra/bootstrap` una vez (bucket versionado/cifrado + bloqueo), `prevent_destroy` y backend configurado por entorno. |
| **Dominio y TLS** | Sin dominio no hay cookies de refresh fiables en Prod ni HSTS completo | Challenge: dominio CloudFront. Prod: ACM `us-east-1` + Route 53; validar cookies y `SameSite` con el dominio final. |
| **pg_trgm en RDS** | La búsqueda con comodín inicial no usa índice | `CREATE EXTENSION IF NOT EXISTS pg_trgm` en Flyway (soportada en RDS); índice GIN sobre `lower(name)`. |
| **Límites** | 29 s en API Gateway, 6 MB de payload | Aceptables para este caso; documentar. |

### 2.4 Criterios de aceptación de plataforma

- [ ] RDS sin IP pública, accesible solo desde los SG de Lambda/Proxy/migradora.
- [ ] Todo el tráfico externo pasa por CloudFront + WAF.
- [ ] Infra reproducible con Terraform (`plan` limpio tras `apply`) y estado remoto creado por `infra/bootstrap` con `prevent_destroy`.
- [ ] Sin secretos en repo, artefactos ni variables de pipeline en texto plano.
- [ ] Spikes de SnapStart/Hikari, RDS Proxy y `pg_trgm` documentados con resultados medidos (SnapStart aplica solo si se migra del contenedor al zip).
- [ ] Prueba de carga básica en QA (cold starts, conexiones, throttling).
- [ ] Limpieza de idempotencia y refresh tokens programada con EventBridge Scheduler (no `@Scheduled` en Lambda), con alarma y DLQ.
- [ ] Migrador Lambda separado (Flyway fuera del arranque de la API) y secretos JWT/DB cargados en runtime desde Secrets Manager.
- [ ] Estimación de costos QA/Prod aprobada.

## 3. Escalabilidad y migración a EKS

### 3.1 Principios "scale-ready" (cambiar la capa de despliegue, no la app)

| Principio | Materialización |
|---|---|
| App agnóstica | Spring Boot estándar; el Web Adapter queda fuera del dominio |
| 12-factor | Config por entorno, logs a stdout, procesos stateless |
| Artefacto portable | Imagen OCI construida con Podman |
| Sin estado en memoria | Rate limit en WAF, JWT sin sesión, caché solo externa |
| Health endpoints | `/actuator/health` listos para probes de ECS/EKS |
| BD por configuración | El mismo código funciona con o sin RDS Proxy |
| Migraciones desacopladas | Flyway como paso/Job independiente |
| Contrato estable | OpenAPI versionado |
| Borde desacoplado | CloudFront enruta `/api/*` a un origen intercambiable (API Gateway hoy, ALB mañana) |
| Límites internos claros | Módulos con fronteras verificadas por ArchUnit |
| IaC modular | Solo cambia el módulo `compute` |
| Observabilidad estándar | OpenTelemetry + logs JSON |

### 3.2 Escalera de escalado

1. **Nivel 0 – Lambda contenedor + RDS Proxy** (inicial).
2. **Nivel 1 – Afinar sin migrar:** provisioned concurrency en horas pico, RDS Proxy en todos los entornos, réplica de lectura, caché (CloudFront para GET públicos del catálogo, ElastiCache), índices y paginación.
3. **Nivel 2 – ECS Fargate:** misma imagen, sin Kubernetes; ALB como nuevo origen. Es el salto más simple con tráfico sostenido.
4. **Nivel 3 – EKS:** solo con los disparadores de 3.3.

### 3.3 Disparadores para EKS (decidir con métricas)

| Señal | Umbral a definir con datos reales |
|---|---|
| Tráfico sostenido | El costo de Lambda supera al de contenedores siempre encendidos (calcular el punto de equilibrio) |
| Latencia | p95/p99 que obligan a pagar provisioned concurrency permanente |
| Conexiones a BD | Límite de conexiones o RDS Proxy como cuello de botella |
| Tipo de carga | WebSockets, streaming, procesos >15 min, batch pesado, sidecars |
| Complejidad | Varios servicios/equipos, service mesh, políticas de red finas, despliegues progresivos avanzados |
| Plataforma | Estándar organizacional en Kubernetes o portabilidad requerida |
| Equipo | Capacidad real para operar clústeres (upgrades, seguridad, costos) |

Si solo se cumple "tráfico sostenido" y no la complejidad, **Fargate suele bastar**.

### 3.4 Arquitectura objetivo con EKS (referencia)

```mermaid
flowchart TB
  U[Usuario] --> CF["CloudFront + WAF"]
  CF -->|"/* estático"| S3[("S3 - React")]
  CF -->|"/api/*"| ALB["ALB<br/>AWS LB Controller"]

  subgraph VPC["VPC - 2/3 AZ"]
    subgraph EKS["EKS"]
      ING[Ingress] --> SVC[Services]
      SVC --> P1["Pod API"]
      SVC --> P2["Pod API"]
      SVC --> P3["Otros servicios"]
      ESO["External Secrets / Pod Identity"]
      HPA["HPA / KEDA"]
    end
    ALB --> ING
    P1 --> RDS[("RDS Multi-AZ + RDS Proxy")]
    P2 --> RDS
  end
  ESO --> SM[Secrets Manager]
  U -.->|"eventos"| MP["Mixpanel"]
  P1 -.->|"logs + trazas"| CW["CloudWatch<br/>Logs + Tracing"]
  CW -.-> DD["Datadog<br/>monitoreo"]
  EKS -.->|"agente / OTel collector"| DD
  ECR[("ECR")] -.-> EKS
  P3 --> Q["SQS / SNS / EventBridge"]
```

### 3.5 Ruta de migración

1. **Imagen:** ya está en ECR; sin cambios de código.
2. **IaC:** reemplazar el módulo `compute` por `eks` (node groups gestionados o EKS Auto Mode, AWS Load Balancer Controller, Pod Identity/IRSA). Red, RDS, S3, CloudFront y WAF no cambian.
3. **Despliegue:** Helm/Kustomize (opcional GitOps con Argo CD); probes, requests/limits, HPA, PDB, NetworkPolicy.
4. **Secretos:** External Secrets Operator hacia Secrets Manager.
5. **Base de datos:** mantener RDS Proxy y ajustar pools por pod.
6. **Tráfico:** añadir el ALB como segundo origen y mover `/api/*` gradualmente (CloudFront continuous deployment o pesos en Route 53); rollback = volver al origen anterior.
7. **Pipelines:** sustituir "publicar alias de Lambda" por `helm upgrade --atomic`; el resto se mantiene.
8. **Retiro:** apagar Lambda y API Gateway tras un periodo de observación.

### 3.6 Cuando la complejidad crece

- **Descomposición:** extraer servicios solo con una razón concreta (escala, equipo, ciclo de despliegue), empezando por módulos ya delimitados (p. ej. `orders`, notificaciones).
- **Mensajería asíncrona:** introducir SQS/SNS/EventBridge **antes** de migrar (funciona igual en Lambda y EKS).
- **Datos:** cada servicio dueño de su esquema; sin joins entre dominios; patrones saga/outbox.
- **Observabilidad:** trazado distribuido, SLOs y alertas por servicio.
- **Seguridad:** NetworkPolicies, admisión, escaneo de imágenes; mTLS/service mesh solo si hay necesidad.
- **Costo y operación:** control plane por clúster, nodos, NAT y balanceadores; upgrades periódicos; guardias y runbooks.
