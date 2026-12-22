# api-reference-springboot: Tareas

Contiene las colas activas y las colas preparadas para versiones planificadas. Lo completado vive en [ARCHIVES.md](ARCHIVES.md).
Reglas en el [protocolo de trabajo](docs/protocols/protocolo-trabajo.md).

## Siguiente paso

Preparar el plan de la versión v0.1 en `docs/plan/`.

## Cola activa

Aún no hay una versión en curso.

- [ ] **SB-1: Base de datos, salud y configuración.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: nada. Archivos: `compose.yaml`, `src/main/resources/`, `src/main/java/com/dcardenasl/apireference/health/`, `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/health/`, `src/test/java/com/dcardenasl/apireference/common/`. Aceptación: (1) V1__init.sql creates users, refresh_tokens, categories, products, audit_entries and jobs as the plan schema says; compose.yaml runs postgres:19; settings come from the A.7 variables. Pruebas: `sh scripts/check.sh one SchemaMigrationTest`. (2) GET /api/v1/health returns 200 with status ok and needs no token. Pruebas: `sh scripts/check.sh one HealthControllerTest`. → `feat: add database schema health and configuration [SB-1]`
- [ ] **SB-2: Errores, JSON estricto y listados.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: SB-1. Archivos: `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/common/`, `src/main/resources/`. Aceptación: (1) Errors are application/problem+json per Annex A.2: 400 for bad JSON or content type, 404 for a non UUID path id, 422 with field codes, 500 without details. Pruebas: `sh scripts/check.sh one ErrorHandlingTest`. (2) Unknown fields give 422 unknown_field, strings are not coerced to numbers, and PATCH tells an absent field from null. Pruebas: `sh scripts/check.sh one StrictJsonTest`. (3) PageResponse and query parsing follow Annex A.3: defaults, limits, sort list with id tiebreak, q escaping and links. Pruebas: `sh scripts/check.sh one PageResponseTest`. → `feat: add problem details strict json and pagination [SB-2]`
- [ ] **SB-3: Autenticación y admin inicial.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: SB-2. Archivos: `src/main/java/com/dcardenasl/apireference/auth/`, `src/main/java/com/dcardenasl/apireference/user/`, `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/auth/`, `src/test/java/com/dcardenasl/apireference/user/`, `src/test/java/com/dcardenasl/apireference/common/`, `src/main/resources/`. Aceptación: (1) login returns access and refresh tokens; bad, unknown or inactive credentials give the same 401; 401 and 403 are problem details with WWW-Authenticate Bearer on 401. Pruebas: `sh scripts/check.sh one AuthControllerTest`. (2) refresh rotates the token, reuse revokes the family, logout revokes it and returns 204; only the hash is stored. Pruebas: `sh scripts/check.sh one AuthServiceTest`. (3) With no users the app creates the admin from ADMIN_EMAIL and ADMIN_PASSWORD; JWT_SECRET under 32 characters stops startup. Pruebas: `sh scripts/check.sh one BootstrapTest`. → `feat(auth): add jwt login refresh rotation and logout [SB-3]`
- [ ] **SB-4: Auditoría.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: SB-3. Archivos: `src/main/java/com/dcardenasl/apireference/audit/`, `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/audit/`, `src/test/java/com/dcardenasl/apireference/common/`, `src/main/resources/`. Aceptación: (1) AuditService records create, update and delete with before and after as Annex A.4 says, in the caller transaction, never with a password. Pruebas: `sh scripts/check.sh one AuditServiceTest`. (2) listAuditEntries and getAuditEntry are admin only, with the filters and sort of Annex A.6; there are no write routes. Pruebas: `sh scripts/check.sh one AuditControllerTest`. → `feat(audit): add audit trail and admin queries [SB-4]`
- [ ] **SB-5: Usuarios y perfil propio.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: SB-4. Archivos: `src/main/java/com/dcardenasl/apireference/user/`, `src/main/java/com/dcardenasl/apireference/auth/`, `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/user/`, `src/test/java/com/dcardenasl/apireference/auth/`, `src/test/java/com/dcardenasl/apireference/common/`. Aceptación: (1) The five admin user operations follow Annex A, forbid demoting, disabling or deleting oneself with 409, revoke refresh tokens and audit each write. Pruebas: `sh scripts/check.sh one UserServiceTest`. (2) users/me reads and updates the own profile; role, email or active are unknown fields; a wrong current_password is 422; user role gets 403 on admin routes. Pruebas: `sh scripts/check.sh one UserControllerTest`. → `feat(user): add user management and own profile [SB-5]`
- [ ] **SB-6: Categorías y productos.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: SB-4. Archivos: `src/main/java/com/dcardenasl/apireference/category/`, `src/main/java/com/dcardenasl/apireference/product/`, `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/category/`, `src/test/java/com/dcardenasl/apireference/product/`, `src/test/java/com/dcardenasl/apireference/common/`. Aceptación: (1) The five category operations follow Annex A, with 409 on duplicate name or delete with products, and audit each write. Pruebas: `sh scripts/check.sh one CategoryTest`. (2) The five product operations follow Annex A with filters, sort and search, 409 on duplicate sku, 422 unknown_reference, and audit each write. Pruebas: `sh scripts/check.sh one ProductTest`. → `feat(catalog): add categories and products [SB-6]`
- [ ] **SB-7: Exportación asíncrona.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: SB-6. Archivos: `src/main/java/com/dcardenasl/apireference/export/`, `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/export/`, `src/test/java/com/dcardenasl/apireference/common/`, `src/main/resources/`. Aceptación: (1) POST products/exports answers 202 with Location; a job is visible only to its owner or an admin; result is 409 until succeeded. Pruebas: `sh scripts/check.sh one ExportControllerTest`. (2) A scheduled worker claims pending jobs with SKIP LOCKED, writes the RFC 4180 CSV of Annex A.6 and marks stale running jobs failed. Pruebas: `sh scripts/check.sh one ExportWorkerTest`. → `feat(export): add asynchronous product export [SB-7]`

### v0.1: referencia Spring Boot

- [ ] **SB-1-R: Base de datos, salud y configuración.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Archivos: `compose.yaml`, `src/main/resources/`, `src/main/java/com/dcardenasl/apireference/health/`, `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/health/`, `src/test/java/com/dcardenasl/apireference/common/`. Aceptación: (1) V1__init.sql creates users, refresh_tokens, categories, products, audit_entries and jobs as the plan schema says; compose.yaml runs postgres:19; settings come from the A.7 variables. Pruebas: `sh scripts/check.sh one SchemaMigrationTest`. (2) GET /api/v1/health returns 200 with status ok and needs no token. Pruebas: `sh scripts/check.sh one HealthControllerTest`. → `feat: add database schema health and configuration [SB-1-R]`
- [ ] **SB-2-R: Errores, JSON estricto y listados.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: SB-1-R. Archivos: `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/common/`, `src/main/resources/`. Aceptación: (1) Errors are application/problem+json per Annex A.2: 400 for bad JSON or content type, 404 for a non UUID path id, 422 with field codes, 500 without details. Pruebas: `sh scripts/check.sh one ErrorHandlingTest`. (2) Unknown fields give 422 unknown_field, strings are not coerced to numbers, and PATCH tells an absent field from null. Pruebas: `sh scripts/check.sh one StrictJsonTest`. (3) PageResponse and query parsing follow Annex A.3: defaults, limits, sort list with id tiebreak, q escaping and links. Pruebas: `sh scripts/check.sh one PageResponseTest`. → `feat: add problem details strict json and pagination [SB-2-R]`
- [ ] **SB-3-R: Autenticación y admin inicial.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: SB-2-R. Archivos: `src/main/java/com/dcardenasl/apireference/auth/`, `src/main/java/com/dcardenasl/apireference/user/`, `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/auth/`, `src/test/java/com/dcardenasl/apireference/user/`, `src/test/java/com/dcardenasl/apireference/common/`, `src/main/resources/`. Aceptación: (1) login returns access and refresh tokens; bad, unknown or inactive credentials give the same 401; 401 and 403 are problem details with WWW-Authenticate Bearer on 401. Pruebas: `sh scripts/check.sh one AuthControllerTest`. (2) refresh rotates the token, reuse revokes the family, logout revokes it and returns 204; only the hash is stored. Pruebas: `sh scripts/check.sh one AuthServiceTest`. (3) With no users the app creates the admin from ADMIN_EMAIL and ADMIN_PASSWORD; JWT_SECRET under 32 characters stops startup. Pruebas: `sh scripts/check.sh one BootstrapTest`. → `feat(auth): add jwt login refresh rotation and logout [SB-3-R]`

## Versiones planificadas

Las versiones aprobadas cuyo plan está listo pueden tener una cola preparada aquí. No es ejecutable hasta que David apruebe iniciar la versión y se cumplan sus dependencias.

<!-- Formato de una cola:

### v0.1: <entrega>

Plan: docs/plan/<fecha>-v0.1-implementacion.md · ADR: docs/adr/0001-<tema>.md · Roadmap: ROADMAP.md

- [ ] **ABC-1: Título corto.** Depende de: nada. Casos: C1, C2. Archivos: src/...
      → feat(scope): subject in english
-->

## Gates externos abiertos

Verificaciones que no se pudieron ejecutar. Se cierran solo con evidencia escrita.
Revisión en cada release con `dcl gate-report`.

(ninguno)

<!-- Formato de un gate:

- [ ] **V01-VERIFY: Qué falta verificar.** **Pendiente, sin evidencia:** motivo y cómo se cerrará.
-->
