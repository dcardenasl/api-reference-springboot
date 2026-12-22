# Protocolo de propagación del kit (`kit-sync`)

Cómo mantener actualizados los archivos del kit de proceso en los proyectos de la cartera sin pisar sus documentos ni su configuración propia.

## Principios

1. **Dry-run por defecto.** `./dcl kit-sync` solo lee y reporta; nunca escribe en ningún proyecto.
2. **Una sola fuente de verdad.** La lista de archivos gestionados proviene de `archivos_gestionados` en `kit/src/40_release.py`, compartida con `process-init` (hoy en `kit/src/40_release.py`; DCL-REG-2 la reubica).
3. **Lo propio del proyecto se respeta.** Los documentos de proceso (`TASKS.md`, `ROADMAP.md`, `SNAPSHOT.md`, `CHANGELOG.md`, `CLAUDE.md`, `ARCHIVES.md`, `docs/tareas/`, `README*`) están en denylist y nunca se sobrescriben.
4. **Aprobación explícita por proyecto.** `--aplicar` exige `--proyecto <id>` (y confirmación de David por cada derivado); nunca aplica en lote.

## Uso

```sh
./dcl kit-sync [--proyecto <id>] [--json]
./dcl kit-sync --aplicar --proyecto <id> [--forzar] [--json]
```

- **Códigos de salida:** `0` al día / aplicado sin errores; `1` con deriva, error de proyecto o árbol sucio; `2` registro inválido, proyecto inexistente o `--aplicar` sin `--proyecto`.
- **Columna `atraso_kit` en `./dcl portfolio`:** clasifica cada proyecto como `al día`, `desfasado (versión)`, `hash distinto`, `sin kit` o `fuera de alcance` (`stand-by` sin `.dcl/`).

## Alcance de archivos gestionados

- **Se actualizan con `--aplicar`:** `.dcl/dcl.py`, `.dcl/evento.schema.json`, `.dcl/remediacion.schema.json`, `.dcl/etapa.schema.json`, y en `.dcl/config.json` **únicamente** la clave `kit_version` (conservando intactos `doc_check`, `comandos`, `manifiestos`, etc.).
- **Solo si ya existen:** `.dcl/hooks/*` y `docs/protocols/*.md` (no se instalan en proyectos que no los tienen).
- **Solo informativos:** `.github/workflows/*` (se listan como `informativo_workflow` en dry-run; `--aplicar` nunca los modifica para proteger el presupuesto de Actions).

## Guardas y commit en el derivado

1. **Árbol sucio:** `--aplicar` se niega si `git status --porcelain` no está vacío (salvo `--forzar`).
2. **Prevalidación atómica:** todos los destinos, orígenes y `.dcl/config.json` se validan antes de escribir el primer archivo; las escrituras usan archivo temporal y reemplazo atómico.
3. **Commit:** `--aplicar` no hace commit, push ni tag. Los cambios se revisan y commitean dentro del repositorio destino usando `commit-flow` con el mensaje sugerido `chore(kit): sync kit to <version>`.
