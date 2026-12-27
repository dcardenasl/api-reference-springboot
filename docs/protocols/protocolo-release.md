# Protocolo de release

Una sola forma de llegar a `main`. Procedencia: GitCanvas y el plugin ci4-kit; mantenido en dcl-os.

## Ramas

- `main` nunca recibe commits directos. Su único commit propio es el que la creó.
- Todo el trabajo va a `dev`, que es permanente y nunca se borra después de un merge.
- `main` solo cambia por merge de un PR `dev` a `main`, y ese PR solo lo abre el flujo de
  release. El hook `pre-push` rechaza push a `main`.

## Pasos

1. **Auditar:** último tag en `main`, `git log main..dev`, estado del CHANGELOG. Saltar el
   repo si lo único pendiente son archivos de herramientas (AGENTS.md, GEMINI.md, capa de
   inteligencia) sin cambio funcional.
2. **Versión por SemVer** (`feat` sube minor, el resto patch; cambio incompatible antes de
   1.0 sube minor). **Confirmar con David antes de seguir.**
3. **Cierre documental** según la lista de cierre del [protocolo de trabajo](protocolo-trabajo.md#3-cierre-de-versión-una-sola-lista):
   manifiestos, CHANGELOG, README, roadmap, cola archivada, gates, ADR y verificación.
4. **Commit `chore: release vX.Y.Z`** como último commit de `dev`, creado con `commit-flow`. El push de `dev` solo con autorización explícita de David (CLAUDE regla 6).
5. **PR `dev` a `main`**, en el idioma de los archivos públicos del proyecto (inglés en repos públicos), con una descripción real: qué cambia, por qué importa, cómo se verificó con salidas reales, lo no verificado y los pasos para quien ya usa la versión anterior. No se copia el CHANGELOG. Sin atribución de IA.
   **Parar y esperar la aprobación de David.**
6. **Probar el workflow de release desde `dev`.** Todo cambio a `release.yml` se prueba desde `dev` antes del PR
   (`workflow_dispatch`). **Un solo PR por versión**: cualquier arreglo en `main` posterior al merge se detiene y se
   pregunta a David.
7. **Merge con `dcl release-merge <PR>`**, nunca con `gh pr merge` directo (el hook de Claude lo rechaza). Fusiona solo si,
   sobre el SHA del head del PR, existen todos los jobs de `quality` y todos los checks y estados de commit (Dependabot, CodeQL,
   escáneres incluidos) terminan en `success`. Bloquean: cero checks, pendiente, fallo, cancelado y `skipped` no declarado. Si
   `quality` no se disparó, lo lanza con `workflow_dispatch` sobre la rama del PR, tras verificar que sigue en ese SHA (solo cuentan los
   resultados de ese SHA); lo pausado se aprueba o relanza. Espera como
   máximo 10 minutos y, al vencer, no fusiona. Usa `--match-head-commit`, `--merge`, nunca `--squash` ni
   `--delete-branch`. Una suite sin ningún job se informa y no cuenta. Un fallo real se corrige en `dev` con un commit
   nuevo. Verificar que `dev` siga viva.
8. **Tag `vX.Y.Z` solo sobre `main`**, y push del tag. Nunca un tag en `dev`.
9. **El workflow `release.yml`** crea el GitHub Release extrayendo la sección del CHANGELOG.
   Nunca `gh release create` a mano. Si falta la sección `## [X.Y.Z]`, el workflow falla:
   no etiquetar sin ella. Si el release queda en borrador, publicarlo con
   `gh release edit vX.Y.Z --draft=false`.
10. **Verificar** que hay una ejecución de `release.yml` para el tag y que termina en verde
    (`gh run list --workflow release.yml`), y el release (`gh release view`). Sin ver la ejecución y
    la release, la publicación no está terminada. Si el paquete se publica en un registro
    (Packagist, npm), comprobar además que la versión aparezca antes de actualizar a los consumidores.

## Reintentar un release fallido

No se borra ni se mueve un tag publicado. Si tras el push del tag no aparece ninguna ejecución,
se relanza el mismo tag: `gh workflow run release.yml -f tag=vX.Y.Z`. Si la causa está en el
código, se corrige, se fusiona el arreglo a `main` y se relanza el workflow con el tag existente.
Si el arreglo exige cambiar `main` después del tag, **parar y preguntar a David**: mover el tag es
una excepción que solo él aprueba.

`release.yml` debe admitir ese reintento: `workflow_dispatch` con la entrada `tag`, usada como
`ref` del checkout y como versión. `dcl release-check` bloquea (RC7) si no es así.

## Repos con dependencias entre sí

Los repos con dependencias entre sí se publican en orden de dependencias. Su orden concreto vive en la documentación de su base, fuera de dcl-os.

## Versionado de proyectos derivados

Decisión de David, 2026-11-19. Un proyecto que nace de una base (por ejemplo una copia de
`ci4-website-suite`) lleva dos ejes de versión que nunca se mezclan:

| Eje | Dónde vive | Quién lo mueve |
|---|---|---|
| **Versión del proyecto** | sus propios tags `vX.Y.Z`, sus manifiestos y su CHANGELOG | el proyecto, por su propio SemVer |
| **Versión de la base** | `BASE_VERSION` (`tag=` y `commit=` con el SHA completo) | solo una actualización de base (`BASE-UPDATE`) |

Reglas:

1. **Arranque.** El proyecto nace en `0.0.0`, sin tag. Su primera release es `0.1.0`. El número de
   la base no se hereda: una base en `1.3.0` no hace al proyecto `1.3.0`.
2. **`1.0.0` es una compuerta de David**: la primera versión en producción para usuarios reales.
   Mientras tanto el proyecto es `0.x`.
3. **La base se registra, no marca el ritmo.** Cada release del proyecto indica sobre qué base
   corre. Actualizar la base es un cambio del proyecto y se versiona por su impacto (patch o
   minor), no por el número de la base. No hay obligación de seguir cada release de la base;
   las correcciones de seguridad sí son obligatorias. `base-drift` mide el atraso.
4. **CHANGELOG propio.** Empieza en `[Unreleased]` con una nota de origen (base, tag y SHA). La
   historia de la base se consulta en el repo de la base, no se arrastra a la copia.
5. **Tags sin prefijo.** Los tags del proyecto siguen siendo `vX.Y.Z`: son repos distintos y las
   herramientas (`release-check`, workflows) esperan esa forma.
6. **`BASE_VERSION` completo.** `commit=` con los 40 caracteres, y la línea de la base: `tag=vX.Y.Z` si la
   copia es exactamente ese tag, o `after_tag=vX.Y.Z` y `commits_after=N` si es un snapshot posterior (el último
   tag publicado del que desciende, al estilo de `git describe`). Nunca se inventa un tag que la copia no es.
   Un `version=dev` o un SHA corto no sirve para medir el atraso ni para auditar de dónde viene la copia.

`dcl release-check` avisa (RC4) cuando `BASE_VERSION` no cumple la regla 6 y (RC5) cuando la
versión del proyecto coincide con el tag de su base. Son avisos para no bloquear a los proyectos
que existían antes de la regla; se corrigen con una tarea de normalización.

`dcl release-check` bloquea (RC6) si `TASKS.md` incumple R8: una fila `[~]` sin su cierre en el registro, o una
nota de cierre dentro de `TASKS.md` (ADR 0025, enmienda 2026-12-03). Los avisos de R8 no bloquean.

## Después de publicar una base

Cada release de una base abre tareas `BASE-UPDATE vX.Y a vZ` en sus derivados con la salida
de `base-drift`. Sin tag no hay release, y sin release no hay propagación.

## Comprobación automática

`dcl release-check <tag>` valida que el tag coincida con todos los manifiestos, que exista una
sección no vacía del CHANGELOG para esa versión y que el tag sea alcanzable desde `main`. Si el
proyecto tiene `BASE_VERSION`, avisa cuando incumple el versionado de derivados (RC4 y RC5).

## CI

El CI de GitHub corre **solo** en el PR a `main` (puerta de calidad, que incluye `dcl doc-check`)
y en los tags de release. Nunca en pushes a `dev` ni a otras ramas: en `dev` el control es
local (hooks). No se crea un workflow con `push: branches` ni con `pull_request` hacia `dev`: el único
`push` permitido es el de `tags` de release, y `pull_request` filtra `branches: [main]`. `workflow_dispatch`
queda permitido porque solo corre cuando David lo lanza. Un `schedule` consume minutos y requiere su decisión.

Se verifica con `dcl workflow-check` (reglas y salidas en `kit/dcl.py`); el hook `pre-push` del kit lo ejecuta
antes de cada push (escape deliberado: `ALLOW_CI_TRIGGERS=1`) y `./dcl portfolio` muestra el estado de cada
proyecto en la columna `ci`.

El saldo y la reserva para publicar se gobiernan por el
[protocolo de presupuesto de GitHub Actions](protocolo-minutos-actions.md). Si el saldo no
cubre las puertas obligatorias, el release espera; el trabajo local continúa con las tareas
aprobadas de versiones siguientes.
