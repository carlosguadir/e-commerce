# Go-live (Bloque C)

> Documento de soporte del plan de ejecución (`../plan.md`).
> Se ejecuta después de aceptar el Bloque A y la plataforma de `architecture.md`. El CI de PR está en `../plan.md` §10.

## 1. Pipelines de despliegue

Autenticación a AWS con **GitHub Actions OIDC** (sin access keys), con roles de **mínimo privilegio** por entorno y pipeline. **Build once, deploy many**: el mismo artefacto se promueve de QA a Prod.

| Pipeline | Disparador | Etapas |
|---|---|---|
| Build & Package | merge a `main` | zip Lambda + imagen OCI (Podman) → Trivy → S3/ECR (tag = SHA) |
| Deploy QA | automático | Lambda migradora → versión Lambda → alias `qa` → smoke → Playwright → ZAP baseline |
| Deploy Prod | tag `vX.Y.Z` + **aprobación manual** | migradora → promover la misma versión → **canary CodeDeploy** (10 % → 100 %) → smoke de solo lectura → rollback automático por alarmas |
| Frontend | QA auto / Prod con aprobación | build con config del entorno → `s3 sync` → invalidar `/index.html` |
| Infra | PR / merge | `fmt`, `validate`, `tflint`, `checkov` → `plan` en el PR → `apply` QA auto, Prod con aprobación |

Criterios:

- [ ] Branch protection: ningún merge sin CI verde.
- [ ] La versión en Prod es idéntica a la validada en QA.
- [ ] Rollback automático ante alarmas durante el canary.
- [ ] Migraciones antes del tráfico nuevo y compatibles hacia atrás.
- [ ] Entornos de GitHub con revisores obligatorios para Prod.
- [ ] Imagen OCI construida con Podman y escaneada en cada release.
- [ ] Reportes de escaneo y E2E guardados como artefactos.

## 2. Datos y continuidad

- Objetivos propuestos: **RPO ≤ 5 min** (PITR) y **RTO ≤ 1 h** (se cierran con el negocio).
- Backups automáticos con retención de 7–14 días, **protección contra borrado** y snapshot final en RDS Prod.
- **Simulacro de restauración** (PITR a una instancia nueva) documentado antes del go-live.

## 3. Operación

- Monitores de Datadog (y alarmas nativas de CloudWatch vía SNS) con destino real (Slack/email/on-call) y propietario definido.
- **Runbooks:** rollback de despliegue, restauración de BD, rotación de claves JWT, respuesta a incidentes.
- **AWS Budgets** con alertas de costo; etiquetas de costo por entorno.
- CloudTrail activo, logs de WAF, GuardDuty (opcional).

## 4. Seguridad de plataforma

- Roles IAM de mínimo privilegio para pipelines y para la Lambda.
- Estado de Terraform cifrado, versionado y con acceso restringido; detección de *drift* periódica.
- Rotación planificada de la clave JWT (JWKS con dos claves) y de las credenciales de BD.
- Actualización continua de dependencias y revisión de imágenes base.

## 5. Privacidad y legal (Colombia)

- Política de tratamiento de datos personales y autorización explícita en el registro (**Ley 1581 de 2012, habeas data** — validar con asesoría legal). El campo `acceptedPrivacyPolicy` del contrato se exige en Prod y es opcional en local/QA.
- Minimización de datos, **sin PII en logs**, retención definida.
- Analítica (Mixpanel) únicamente con consentimiento, sin PII y con procedimiento de eliminación de datos del usuario (`operations.md` §5).
- Procedimiento para consulta, corrección y **eliminación/anonimización** de cuentas.

## 6. Backlog necesario para un e-commerce real (fuera del challenge)

Pagos con un PSP (checkout alojado; nunca almacenar tarjetas), verificación de email, recuperación de contraseña, expiración de reservas de stock, impuestos y envíos, panel de administración, notificaciones transaccionales.

## 7. Checklist Go / No-Go

- [ ] Bloque A aceptado (`../plan.md` §12) y E2E verde en QA.
- [ ] Spikes de SnapStart/Hikari/RDS Proxy resueltos.
- [ ] Prueba de carga con resultados dentro de los SLOs.
- [ ] Restauración de BD probada; alarmas y runbooks activos.
- [ ] Sin credenciales por defecto; primer admin creado por el procedimiento seguro.
- [ ] WAF, headers y CSP verificados; ZAP sin hallazgos altos.
- [ ] Presupuesto y alertas de costo configurados.
- [ ] Política de privacidad publicada y aceptación registrada.
