# api-reference-springboot: Archivo de entregas

Registro de lo completado, con su evidencia. Se escribe una vez por versión publicada.
Reglas en el [protocolo de trabajo](docs/protocols/protocolo-trabajo.md#2-archivesmd-lo-completado-con-su-evidencia).

## Índice

- [v0.2: contrato e imagen de producción (SB-21 y SB-22; publicada como v0.2.0)](#v02-contrato-e-imagen-de-producción-sb-21-y-sb-22-publicada-como-v020)
- [v0.1: referencia Spring Boot (SB-1 a SB-20; publicada como v0.1.0)](#v01-referencia-spring-boot-sb-1-a-sb-20-publicada-como-v010)

### v0.2: contrato e imagen de producción (SB-21 y SB-22; publicada como v0.2.0)

Plan: `api-reference-spec`, `docs/plan/2026-12-27-v0.2-implementacion.md` · Verificación: [v0.2](docs/verification/v0.2.md) · Tareas integradas: [docs/tareas/v0.2.md](docs/tareas/v0.2.md)

Gates abiertos: ninguno.

- [x] **SB-21: Reglas nuevas del contrato.** → `fix: follow the v0.2 contract rules [SB-21]`
- [x] **SB-22: Imagen de producción.** → `build: add the production image [SB-22]`

### v0.1: referencia Spring Boot (SB-1 a SB-20; publicada como v0.1.0)

Plan: [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md) · ADR: [0001](docs/adr/0001-package-layout.md), [0002](docs/adr/0002-postgresql-job-queue.md), [0003](docs/adr/0003-jwt-refresh-rotation.md) · Verificación: [v0.1](docs/verification/v0.1.md) (evidencia en `docs/verification/v0.1/`) · Tareas integradas: [docs/tareas/v0.1.md](docs/tareas/v0.1.md) · Release: pendiente (tag `v0.1.0` sobre `main`, tras el merge del PR de `dev`).

Gates abiertos: ninguno.

Cierres con límite de la cola de v0.1. Su fila original quedó `[~]` y se reemplazó por una sucesora `-R`, que es la que se construyó (detalle en [docs/tareas/cierres-con-limite.md](docs/tareas/cierres-con-limite.md)). Las siete filas no construyeron nada por sí mismas:

- [~] **SB-1: Base de datos, salud y configuración.** Reemplazada por SB-1-R. → `feat: add database schema health and configuration [SB-1-R]`
- [~] **SB-2: Errores, JSON estricto y listados.** Reemplazada por SB-2-R. → `feat: add problem details strict json and pagination [SB-2-R]`
- [~] **SB-3: Autenticación y admin inicial.** Reemplazada por SB-3-R. → `feat(auth): add jwt login refresh rotation and logout [SB-3-R]`
- [~] **SB-4: Auditoría.** Reemplazada por SB-4-R. → `feat(audit): add audit trail and admin queries [SB-4-R]`
- [~] **SB-5: Usuarios y perfil propio.** Reemplazada por SB-5-R. → `feat(user): add user management and own profile [SB-5-R]`
- [~] **SB-6: Categorías y productos.** Reemplazada por SB-6-R. → `feat(catalog): add categories and products [SB-6-R]`
- [~] **SB-7: Exportación asíncrona.** Reemplazada por SB-7-R. → `feat(export): add asynchronous product export [SB-7-R]`

Tareas integradas (SB-1-R a SB-20, con sus sucesoras SB-8-R, SB-11-R a SB-14-R): ver [docs/tareas/v0.1.md](docs/tareas/v0.1.md). Sus commits están en el historial de `dev`. La última, `SB-20`, es la CI de publicación: `ci: add quality and release workflows [SB-20]`.
