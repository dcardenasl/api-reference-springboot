# Protocolo de adopción de un proyecto existente

Cómo entra al proceso DCL un proyecto que ya tiene historia, documentos y, a veces, su propio
proceso. Su objetivo es no perder nada que ya funciona y dejar una línea base que demuestre
el punto de partida.

## Principios

1. **Nada se sobrescribe.** `process-init` no pisa archivos existentes; lo que ya existe se
   concilia a mano, con David delante.
2. **Lo ajeno se respeta.** Si el proyecto ya tiene protocolos, hooks o CI, se usan `--no-protocols`
   y `--no-hooks`. Duplicarlos es deuda.
3. **Primero se mide, después se cambia.** La línea base se escribe antes de cualquier cambio de
   proceso.
4. **La entrada es una decisión de David.** Adoptar es un cambio de alcance: se confirma con él
   antes de empezar.

## Fases

### 0. Decisión (David)
- Confirmar que el proyecto entra al proceso y su día y foco en `portfolio.yaml`.
- Confirmar si tiene una base (`base:`) y cuál es la versión de referencia.
- Si el proyecto es público, confirmar el idioma de sus archivos públicos (inglés en los repos públicos).

### 1. Auditoría de solo lectura
Ejecutar `./dcl adopcion --proyecto <id>` (`src/dcl_os/adopcion.py`, solo lectura). El informe lista:
- rama, remoto, cambios sin commitear, commits sin subir y último commit;
- etiquetas semver publicadas;
- documentos presentes (`CLAUDE.md`, `README.md`, `TASKS.md`, `ROADMAP.md`, `CHANGELOG.md`, `ARCHIVES.md`, `SNAPSHOT.md`);
- workflows de CI y en qué ramas corren al hacer push;
- hooks propios de git instalados;
- lockfiles presentes (para las auditorías de dependencias).

El informe no ejecuta pruebas ni toca nada. Las pruebas van en la fase 2.

### 2. Línea base (se escribe antes de cambiar nada)
- Ejecutar las pruebas del proyecto y anotar el número de pruebas y el resultado real.
- Ejecutar su auditoría de dependencias (`composer audit`, `npm audit`, `cargo audit`) y anotar los avisos.
- Anotar el tamaño de la deuda visible: TODO y lints silenciados, archivos mayores de 1.000 líneas,
  pendientes en `TASKS.md`.
- Guardar el informe en `runs/<fecha>-adopcion-<id>/LINEA-BASE.md`, con los comandos y su salida.

### 3. Instalación del kit
```sh
./dcl process-init --profile <perfil> --target <ruta> --name "<Proyecto>" [--no-hooks] [--no-protocols]
```
- Revisar la lista de `= ya existía, no se tocó`. Cada archivo existente se concilia a mano:
  el `TASKS.md` o el `ROADMAP.md` propio se mantiene y se le agregan las secciones que el
  kit exige (`doc-check` dirá cuáles faltan).
- `SNAPSHOT.md` se crea desde la plantilla y se completa con el estado real de la línea base.
- `kit_version` queda en `.dcl/config.json`.

### 4. Validación
- `python3 .dcl/dcl.py doc-check`: debe pasar, o los errores quedan como deuda escrita en `TASKS.md`.
- `./dcl hoy --proyecto <id>` debe mostrar el estado sin errores.
- Las pruebas del proyecto deben seguir igual que en la línea base (mismo número, mismo resultado).

### 5. Commit
Un solo commit de adopción en `dev`, con el mensaje `chore: adopt dcl process kit`. No se hace
push sin la aprobación de David, y no se agrega CI nuevo en `dev`: el CI de GitHub solo corre
en PR a `main` (regla 12 de `CLAUDE.md`).

### 5b. Roadmap inicial
- El `ROADMAP.md` de un proyecto adoptado no se escribe por inferencia: se corre `grill-me` con David sobre los objetivos del proyecto (protocolo del roadmap, «Entrevista de objetivos») y se registra el resumen en el campo **Entrevista** de la primera entrada del registro.

### 6. Primera sesión
- `abrir-sesion` al empezar y `cerrar-sesion` al terminar, según la sección 8 del protocolo de trabajo.
- Su primer `SNAPSHOT.md` real es la prueba de que el ciclo funciona en ese proyecto.

## Niveles de adopción

| Nivel | Cuándo | Comando | Qué instala |
|---|---|---|---|
| lite | banda lite (5 a 7) o proyecto sin versiones activas | `process-init --lite` | ROADMAP, TASKS, ARCHIVES, SNAPSHOT y `.dcl/`; sin hooks, protocolos, CI ni carpetas `docs/` |
| completo | banda ciclo completo (8 o más) o versión en curso | `process-init` | todo lo de la fase 3 |

La banda sale del puntaje de 4 ejes (`valor`, `base`, `riesgo`, `energia`, de 0 a 3) que David
asigna en `radar/candidatos.yaml`. `./dcl intake` lista los repositorios de la raíz que aún no
están en `portfolio.yaml`, con su stack, su actividad y su banda; solo propone. Un proyecto lite
sube a completo cuando David lo decide, ejecutando `process-init` sin `--lite` (no pisa nada).

## Qué no es la adopción

- No es reescribir el proyecto ni cambiar su stack.
- No es migrar su CI a los workflows del kit: los workflows se incorporan solo si David lo decide,
  porque cambian lo que corre en GitHub.
- No es publicar. Un proyecto adoptado sigue su propio flujo de release.

## Criterio de cierre

El proyecto está adoptado cuando: la línea base está escrita, el `doc-check` pasa o sus pendientes
están en `TASKS.md`, el `SNAPSHOT.md` describe el estado real, y David aprobó el commit de adopción.

Para actualizar los archivos del kit después del alta inicial sin pisar documentos ni configuración propia, sigue [el protocolo de kit-sync](protocolo-kit-sync.md).
