# api-reference-springboot: Snapshot

> Actualizado: 2026-12-26 · Lo escribe `cerrar-sesion`; lo lee `abrir-sesion` y `./dcl hoy`.
> Mantenerlo corto: esto no es un registro, es la forma de retomar en frío.

## Dónde quedé

v0.1.0 cerrada documentalmente en `dev` (CHANGELOG, ROADMAP, ARCHIVES y `docs/verification/v0.1.md`). David aprobó la
publicación como repositorio público de `dcardenasl`. Aún no hay commit de release, PR, merge ni tag.

## Próximo paso

Con aprobación de David, cada paso por separado: commit `chore: release v0.1.0` como último de `dev` (skill
`commit-flow`), PR de `dev` a `main` (skill `release`), merge, tag `v0.1.0` sobre `main` y comprobación de `release.yml`.

## Bloqueos

- (ninguno)

## Decisiones pendientes de David

- Aprobar, por separado, el commit de release, el merge a `main` y el tag `v0.1.0`.
- Próxima entrega del roadmap: por decidir. Ninguna versión planificada en este repo.
- Observaciones no bloqueantes de la verificación, para decidir: O4 (credenciales de desarrollo por defecto en
  `application.properties`), O5 (la creación del admin inicial no se audita) y O6 (`ArchitectureTest` cubre menos
  funcionalidades de las que promete SB-D07).

## Verificado y no verificado

- Verificado hoy (2026-12-26): `sh scripts/check.sh verify` con rc 0 (JDK 25); conformidad 5 de 5 contra
  `api-reference-spec` en `a68023e`, con la aplicación arrancada desde `spring-boot:run` (JDK 25) y PostgreSQL 19 de
  `compose.yaml`.
- Verificado antes (2026-12-22): pruebas, clon limpio, arranque del jar, exportación de 1000 productos y recuperación de
  un job tras matar la JVM (`docs/verification/v0.1/`).
- No verificado: los workflows de GitHub Actions (`quality.yml` y `release.yml`) hasta que corran en el PR a `main` y en
  el tag. Despliegue fuera de este equipo.

## Comandos para retomar

```bash
git branch --show-current
git status --short
python3 .dcl/dcl.py doc-check
```
