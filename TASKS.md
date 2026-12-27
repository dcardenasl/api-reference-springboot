# api-reference-springboot: Tareas

Contiene las colas activas y las colas preparadas para versiones planificadas. Lo completado vive en [ARCHIVES.md](ARCHIVES.md).
Reglas en el [protocolo de trabajo](docs/protocols/protocolo-trabajo.md).

## Siguiente paso

v0.1.0 cerrada en `dev` (CHANGELOG, ROADMAP, ARCHIVES y [verificación](docs/verification/v0.1.md)). Pendiente, cada paso
con aprobación de David: commit `chore: release v0.1.0` como último de `dev`, PR de `dev` a `main`, merge, tag `v0.1.0`
sobre `main` y comprobación de `release.yml`. Después, David decide la próxima entrega.

## Cola activa

Vacía. La cola de v0.1 está archivada en [ARCHIVES.md](ARCHIVES.md). Las filas `SB-1` a `SB-7` quedaron `[~]` con cierre
con límite y se reemplazaron por sus sucesoras `-R`, integradas en [docs/tareas/v0.1.md](docs/tareas/v0.1.md).

### v0.2: contrato e imagen de producción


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
