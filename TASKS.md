# api-reference-springboot: Tareas

Contiene las colas activas y las colas preparadas para versiones planificadas. Lo completado vive en [ARCHIVES.md](ARCHIVES.md).
Reglas en el [protocolo de trabajo](docs/protocols/protocolo-trabajo.md).

## Siguiente paso

Preparar el plan de la versión v0.1 en `docs/plan/`.

## Cola activa

Aún no hay una versión en curso.

- [ ] **SB-1: Base de datos, salud y configuración.** Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md). Depende de: nada. Archivos: `compose.yaml`, `src/main/resources/`, `src/main/java/com/dcardenasl/apireference/health/`, `src/main/java/com/dcardenasl/apireference/common/`, `src/test/java/com/dcardenasl/apireference/health/`, `src/test/java/com/dcardenasl/apireference/common/`. Aceptación: (1) V1__init.sql creates users, refresh_tokens, categories, products, audit_entries and jobs as the plan schema says; compose.yaml runs postgres:19; settings come from the A.7 variables. Pruebas: `sh scripts/check.sh one SchemaMigrationTest`. (2) GET /api/v1/health returns 200 with status ok and needs no token. Pruebas: `sh scripts/check.sh one HealthControllerTest`. → `feat: add database schema health and configuration [SB-1]`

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
