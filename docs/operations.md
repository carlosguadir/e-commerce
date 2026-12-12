# Operación, observabilidad y analítica

> Documento de soporte del plan de ejecución (`../plan.md`, §9).
> El plan define el comportamiento que implementa el código (`X-Correlation-Id`, filtro, MDC, `ProblemDetail`, logs JSON). Este documento cubre la operación: CloudWatch, Datadog, Mixpanel y el runbook de soporte.

## 1. Identificadores

- **Cabecera elegida: `X-Correlation-Id`.** Es el nombre más reconocido para seguir una acción de usuario entre componentes. `X-Ecommerce-Id` se descarta porque ata el nombre al producto y no comunica su función; `X-Request-Id` suele significar "un id por salto", no por flujo.
- **Complementa, no reemplaza,** a otros identificadores:

| Identificador | Origen | Propósito |
|---|---|---|
| `X-Correlation-Id` | Frontend | Seguir una acción de usuario entre todos los componentes; es el que se muestra en la UI |
| `traceparent` (W3C) | OpenTelemetry/X-Ray | Trazado distribuido con spans y tiempos |
| `x-amz-cf-id` | CloudFront | Diagnóstico en el borde |
| `requestId` de API Gateway / `awsRequestId` de Lambda | AWS | Diagnóstico de plataforma |
| `Idempotency-Key` | Frontend | **Semántica de negocio** (evitar órdenes duplicadas); no es de observabilidad |

## 2. Flujo de una acción

```mermaid
sequenceDiagram
  participant B as Navegador (React)
  participant CF as CloudFront + WAF
  participant AG as API Gateway
  participant L as Lambda (Spring Boot)
  participant DB as RDS

  B->>CF: POST /api/orders<br/>X-Correlation-Id: c0ffee...
  CF->>AG: reenvía X-Correlation-Id + traceparent
  AG->>L: requestId de AG + cabeceras
  Note over L: CorrelationIdFilter valida o genera el id,<br/>lo guarda en MDC y lo registra en cada log
  L->>DB: consulta (log con correlationId)
  L-->>B: 201 + X-Correlation-Id (eco)
  Note over B,L: Si falla: ProblemDetail incluye correlationId<br/>y la UI muestra "Referencia: c0ffee..."
```

## 3. CloudFront, API Gateway y CloudWatch

- **CloudFront:** la *origin request policy* de `/api/*` reenvía `X-Correlation-Id` y `traceparent` (ver `architecture.md` §2.3).
- **API Gateway:** *access logs* con `$context.requestId`, `$context.status` y la cabecera `$request.header.X-Correlation-Id`.
- **CloudWatch Logs:** un grupo por servicio y entorno; retención de 30 días en QA y 90 en Prod (se cierra en `../plan.md` §13).
- **Búsqueda:** consulta de ejemplo en Logs Insights:
  `fields @timestamp, level, message, path, status | filter correlationId = "<id>" | sort @timestamp asc`
- **Alarmas y métricas:** *metric filters* sobre `level = "ERROR"` y sobre 5xx por ruta; panel con tasa de error, latencia p95 y *throttles*.
- **Trazado (CloudWatch):** X-Ray/Application Signals con instrumentación OpenTelemetry (ADOT) y `traceparent`; el `traceId` aparece en los logs para saltar del log a la traza y viceversa.
- **Runbook de soporte:** "usuario reporta error → pedir la *Referencia* → buscar en Logs Insights → seguir `traceId`".
- **Escalado a EKS:** sin cambios en la aplicación; solo cambia el colector (sidecar/DaemonSet de OpenTelemetry) y el destino de los logs.

## 4. Datadog (monitoreo)

- **Integración:** integración oficial con AWS mediante un rol IAM de solo lectura creado con Terraform, y **extensión de Lambda de Datadog** para métricas mejoradas y personalizadas.
- **Sin doble trazado:** el tracing vive en CloudWatch. **No** se añade el agente Java de APM de Datadog a la Lambda salvo que se mida su impacto en el cold start y se decida cambiar de herramienta de trazas.
- **Logs:** permanecen en CloudWatch con su retención; el reenvío a Datadog (Forwarder o Firehose) es opcional y **filtrado** (p. ej. solo `WARN/ERROR`), porque la ingesta de logs es el rubro que más encarece.
- **Contenido como código:** monitores, dashboards y SLOs en Terraform (proveedor de Datadog) y versionados en `infra/`.
- **Monitores base (golden signals):** tasa de error 5xx, latencia p95, *throttles* y errores de Lambda, duración de cold starts, conexiones y CPU de RDS, fallos de la migradora, costo anómalo. SLOs iniciales: disponibilidad 99,5 %, p95 de API < 500 ms (excluyendo cold start), tasa de error < 1 %.
- **Alertas:** hacia Slack/email/on-call, con propietario y *runbook* enlazado en cada monitor.
- **Secretos:** la clave de API de Datadog se guarda en Secrets Manager; nunca en variables en texto plano.
- **Correlación:** `correlationId` y `traceId` como atributos/etiquetas en los logs reenviados para saltar de un monitor al log y a la traza en CloudWatch.
- **Opcional:** Datadog Synthetics para *smoke* de producción, evitando solaparlo con el smoke de Playwright.

## 5. Mixpanel (analítica del frontend)

- **Implementación:** `mixpanel-browser` encapsulado en `shared/analytics/analytics.ts`; los componentes llaman a `analytics.track(...)` con **eventos tipados** (sin cadenas sueltas).
- **Consentimiento primero:** inicializar con *opt-out* por defecto y habilitar solo tras aceptación explícita (banner de consentimiento), conforme a la Ley 1581 de 2012; revocable en cualquier momento.
- **Sin datos personales:** identificar con un **id seudónimo** (no email ni nombre); desactivar la geolocalización por IP; no enviar texto libre de búsquedas ni contenido de formularios (solo, p. ej., `has_query` y filtros usados).
- **Entornos separados:** un proyecto/token por entorno (QA y Prod); en CI/E2E la analítica se desactiva (`VITE_ANALYTICS_ENABLED=false`) para no contaminar datos.
- **Proxy opcional:** servir el endpoint de Mixpanel bajo el propio dominio mediante un *behavior* de CloudFront permite mantener `connect-src 'self'` y reduce pérdidas por bloqueadores; si no se usa, la CSP permite solo el host regional de Mixpanel.
- **Eventos clave (convención "Objeto Acción"):**

| Evento | Propiedades (sin PII) |
|---|---|
| `Register Completed` / `Login Succeeded` / `Login Failed` | `method`, `reason` (solo en fallos) |
| `Product List Viewed` | `page`, `has_query`, `category`, `price_range` |
| `Product Viewed` | `product_id`, `category` |
| `Cart Item Added` / `Cart Item Removed` | `product_id`, `quantity` |
| `Checkout Started` | `items_count`, `cart_total` |
| `Order Placed` | `order_id`, `total`, `items_count` |
| `Checkout Failed` | `reason`, **`correlation_id`** |

- **Enlace con observabilidad:** los eventos de error incluyen `correlation_id` para conectar el comportamiento del usuario con los logs y trazas.
- **Pérdida por bloqueadores:** métricas críticas de negocio (p. ej. órdenes) se miden también en el backend/Datadog; Mixpanel se usa para embudos y comportamiento, no como fuente contable.
- **Derechos del titular:** procedimiento documentado para eliminar los datos de un usuario en Mixpanel (API de eliminación) al atender solicitudes de supresión.
- **Pruebas:** tests unitarios del wrapper (consentimiento, esquema de eventos, ausencia de PII) y verificación en Playwright de que no se envía nada sin consentimiento.

## 6. Costos y gobierno

- Datadog (hosts/funciones, métricas personalizadas, logs) y Mixpanel (volumen de eventos) **no están en la estimación de costos actual**: añadirlos a la calculadora y a AWS Budgets/alertas de uso antes de aprobar.
- Mantener bajo control la cardinalidad de etiquetas y métricas personalizadas.

## 7. Criterios de aceptación de plataforma

- [ ] Trazas visibles en CloudWatch con `traceId` presente en los logs.
- [ ] Datadog muestra métricas de Lambda, API Gateway, CloudFront y RDS en QA; monitores y SLOs definidos en Terraform.
- [ ] Al menos un monitor por golden signal con destino de alerta y runbook.
- [ ] No hay instrumentación de trazas duplicada (CloudWatch y Datadog APM) sin decisión documentada.
- [ ] Mixpanel no emite eventos sin consentimiento; ningún evento contiene PII (test automatizado).
- [ ] Eventos clave de la tabla implementados y visibles en el proyecto de QA.
- [ ] CSP actualizada (o proxy configurado) y verificada para Mixpanel.
- [ ] Costos de Datadog y Mixpanel incluidos en la estimación y en las alertas de presupuesto.
- [ ] CloudFront y API Gateway reenvían/registran la cabecera; verificado en QA localizando un flujo completo con un solo id.
- [ ] Retención de logs y alarmas por `ERROR` definidas por entorno.
