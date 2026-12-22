# api-reference-springboot: Snapshot

> Actualizado: 2026-12-22 · Lo escribe `cerrar-sesion`; lo lee `abrir-sesion` y `./dcl hoy`.
> Mantenerlo corto: esto no es un registro, es la forma de retomar en frío.

## Dónde quedé

v0.1 implementada en `dev` y verificada (`docs/verification/v0.1.md`). Sin publicar; el repositorio no tiene remoto.

## Próximo paso

Publicar v0.1 con el skill `release`, cuando David lo apruebe. Antes: publicar `api-reference-spec` o quitar el enlace
relativo del README.

## Bloqueos

- (ninguno)

## Decisiones pendientes de David

- Añadir la invariante de último administrador (dos admins pueden degradarse a la vez) o aceptar el riesgo.
- Neutralizar fórmulas en el CSV exportado o aceptar el riesgo.
- Publicación: repositorios, versión y activación del reporte privado de vulnerabilidades en GitHub.

## Verificado y no verificado

- Verificado: pruebas unitarias y de integración, suite de conformidad, clon limpio con caché vacía, arranque del jar,
  exportación de 1000 productos en 1,1 s y recuperación de un job tras matar la JVM (`docs/verification/v0.1/`).
- No verificado: despliegue fuera de este equipo y CI (no hay workflows).

## Comandos para retomar

```bash
git branch --show-current
git status --short
python3 .dcl/dcl.py doc-check
```
