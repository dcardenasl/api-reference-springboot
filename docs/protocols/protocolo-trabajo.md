# Protocolo de trabajo

Cómo se llevan los documentos de ejecución: `TASKS.md`, `ARCHIVES.md`, los planes por
versión, los ADR y los documentos de verificación. Complementa el
[protocolo del roadmap](protocolo-roadmap.md) (qué entra y en qué orden) y el
[protocolo de release](protocolo-release.md) (cómo se publica). Derivado del proceso de
GitCanvas, con carriles por tamaño y vigilancia de gates.

**Qué rige:** las reglas valen para todo lo nuevo. El contenido histórico no se reescribe
para cumplirlas; `dcl doc-check` aplica cada regla desde la versión configurada en
`primera_version_con_plantilla`.

## 0. Carriles por tamaño

El Planificador propone el carril y David lo confirma.

| Carril | Cuándo | Qué exige | Qué no exige |
|---|---|---|---|
| S | Arreglo, ajuste, dependencia | Tarea con ID en `TASKS.md`, un commit, línea de CHANGELOG si el usuario lo nota | Plan, matriz, verificación escrita |
| M | Mejora acotada dentro de una versión ya planificada | Plan ligero de una página (plantilla `plan-ligero.md`) y resultado de las suites en el PR | ADR, documento de verificación aparte |
| L | Una versión: capacidad principal nueva | Todo este protocolo | Nada se omite |

## 1. `TASKS.md`: colas activas y preparadas

Contiene solo trabajo pendiente: colas activas y colas preparadas para versiones planificadas. No guarda estado de producto ni decisiones.

**Se puede preparar una cola** en cualquier momento después de que David apruebe el plan de una versión del roadmap. Si la versión sigue *Planificada*, la cola va bajo `## Versiones planificadas`; no cambia la versión en curso ni hace ejecutables sus tareas.

Un bloque aprobado con release pendiente de asignación también puede tener una cola
preparada bajo ese encabezado. Usa `### <nombre del bloque>`, conserva sus IDs y enlaza
su plan. Al activarlo como trabajo complementario, documenta su corte de trabajo según
la [regla de agrupación](protocolo-roadmap.md#agrupar-trabajo-en-una-publicación).

**La cola pasa a activa** cuando David aprueba iniciar la versión y se cumplen sus dependencias:

1. Existe el plan con su matriz de aceptación.
2. Se crea la sección `### vX.Y: <entrega>` con enlaces al plan, al ADR y al roadmap.
3. Cada tarea lleva un ID con prefijo propio de la versión (`IMG-1`, `ST-3`), estable para
   siempre, su dependencia y los casos de la matriz que cubre.
4. La flecha `→` es el mensaje exacto del commit que la cierra.

Al iniciar la versión, se mueve la sección preparada a `## Cola activa`. Se conservan los IDs y mensajes de commit.

**Formato de línea de tarea** (lo leen las herramientas de cartera; no cambiarlo sin un ADR):

```
- [ ] **ID: Título corto.** Depende de: ... Casos: ... Archivos: ...
      → type(scope): subject in english
  ```

**Se trabaja** con estas reglas:

- La relación tarea–commit es muchos a muchos: una tarea puede requerir varios commits y un commit puede citar
  varios `[ID]`. El integrador marca `[x]` en el commit de integración (ADR 0018, ADR 0019).
- El asunto del commit que marca `[x]` termina en ` [ID]` (uno por cada tarea que cierra, p. ej. `[A][B]` o
  `[A] [B]`). Lo comprueba `tarea-check` desde el hook `commit-msg`; ver `reglas-commit.md`.
- El estado de commits de una tarea se deriva de git (ADR 0027, D3); no se escribe en `TASKS.md`.
- Si algo no estaba previsto, se anota bajo la tarea como `*Hallazgo durante la ejecución:*`.
- Una tarea cancelada se deja ~~tachada~~ con el motivo. Nunca se renumera ni se reusa un ID.
- Los IDs son únicos en todo el archivo.

**Se cierra** al publicar la versión, dentro del flujo de release y antes del commit
`chore: release`: la cola pasa a `ARCHIVES.md`, lo que quedó sin evidencia sube a un gate
(sección 7) y «Siguiente paso» apunta al plan de la versión que sigue.

## 2. `ARCHIVES.md`: lo completado, con su evidencia

Es un registro: se escribe una vez y no se edita, salvo para corregir un enlace roto.

- Una sección por versión publicada, con este encabezado, las más recientes arriba:
  `### vX.Y: <entrega> (<IDs>; publicada como vX.Y.Z)`
- Debajo: enlaces al plan, al ADR, a la verificación y a la release; los gates que quedaron
  abiertos; y las tareas con su estado, hallazgos y mensaje de commit.
- Al inicio hay un índice de secciones, que se regenera al archivar una versión.
- **Para agentes:** no se carga el archivo completo; se lee el índice y la sección pedida.
  Al superar los 150 KB se rota por versión mayor (`ARCHIVES-v0.md`, `ARCHIVES-v1.md`).

## 3. Cierre de versión: una sola lista

Antes del commit `chore: release vX.Y.Z`, en este orden:

1. **Auditoría:** último tag en `main`, `git log main..dev`, estado del CHANGELOG.
2. **Versión por SemVer**, confirmada con David.
3. **Manifiestos** del perfil, todos a la misma versión.
4. **CHANGELOG:** `[Unreleased]` pasa a `[X.Y.Z] (fecha)` y se abre uno vacío.
5. **README:** sección de última versión y características, si el perfil lo exige.
6. **Roadmap:** fila `Publicada`, cabecera y próxima entrega.
7. **`TASKS.md` y `ARCHIVES.md`:** cola archivada, índice regenerado, gates revisados.
8. **ADR y verificación:** el ADR pasa a «Accepted and implemented... Published in vX.Y.Z»; la
   verificación declara lo que no se pudo verificar.
9. **Commit `chore: release vX.Y.Z`** como último de `dev`, PR, merge sin squash, tag sobre
   `main` y comprobación del GitHub Release.

## 4. Plan por versión

`docs/plan/<fecha>-vX.Y-implementacion.md`. Lleva estas secciones, en este orden (se pueden
añadir otras, no quitar estas):

| Sección | Contenido |
|---|---|
| `## Origen y alcance vigente` | Roadmap, registro de alcance y lo que queda fuera |
| `## Contexto observado en el código` | Lo que ya existe y se reutiliza, con fecha |
| `## Decisiones` | Decisiones cerradas con ID (`XXX-D01...`), cada una con su motivo |
| `## Contrato técnico` | Interfaces, tipos, límites y errores |
| `## Matriz de aceptación` | Casos numerados que prueban cada decisión |
| `## Tareas y dependencias` | Tareas con ID, orden, casos que cubren y archivos |
| `## Riesgos y criterios de cierre` | Qué podría fallar y cuándo se considera terminada |

Un plan no contradice el roadmap. Una vez la versión está *En curso*, el plan solo se
actualiza para anotar hallazgos. Si una decisión del plan debe cambiar, se vuelve a David con
**una** pregunta y una recomendación; no se sustituye en silencio.

## 5. ADR

`docs/adr/NNNN-<tema>.md`, con numeración correlativa.

- **Cuándo:** decisión técnica con consecuencias duraderas o costosa de revertir (frontera de
  seguridad, formato persistido, contrato entre capas, dependencia). Una decisión de producto
  va al plan o al roadmap.
- **Secciones:** `Status` (o `Estado`), `Context`, `Decision`, `Consequences`.
- **Estados:** `Proposed` mientras se discute; `Accepted` cuando se decide (ADR 0027);
  la publicación se anota en la verificación de la versión;
  `Superseded by ADR NNNN` si otra decisión lo reemplaza.
- **No se reescribe una decisión aceptada.** Si cambia, se escribe un ADR nuevo que dice
  «Reemplaza el ADR NNNN», y el viejo solo cambia su línea de estado. Las enmiendas siguen las reglas de vida de ADR 0027.

## 6. Documento de verificación

`docs/verification/vX.Y.md`. Lleva:

- `## Suites`: qué se ejecutó y su resultado, con comandos reproducibles.
- `## Límites y gates pendientes`: lo que **no** se verificó, dicho sin suavizarlo.

Regla de honestidad: no se declara verificado lo que no tiene evidencia escrita; una
comprobación omitida va en «Límites y gates pendientes» y nunca se infiere de otra.

## 7. Gates externos y deuda

Un gate es una verificación que no se pudo ejecutar (plataforma, lector de pantalla,
dispositivo). Vive en `TASKS.md` como `Vxx-VERIFY` con «**Pendiente, sin evidencia:**».

- Se abre al publicar la versión si su verificación dejó puntos pendientes.
- **Se cierra solo con evidencia escrita** en `docs/verification/`, no por antigüedad.
- **Revisión en cada release** con `dcl gate-report`: cada gate abierto con su edad en
  versiones. Uno con más de dos versiones sin avance exige una decisión explícita de David:
  programarlo, o aceptarlo como «no verificado» y anotarlo en Known limitations.
- Los gates no bloquean la versión siguiente, pero no se ocultan.
- **Se abren y cierran con comandos**, porque el hook `pre-commit` rechaza editar `TASKS.md` a mano (ADR 0025):
  `dcl gate abrir --id V01-VERIFY --titulo "…" --motivo "…"` y
  `dcl gate cerrar --id V01-VERIFY --evidencia docs/verification/v0.1.md`. El cierre exige una evidencia commiteada
  que nombre el gate y ya no lo declare «Pendiente, sin evidencia»; la fila pasa a `docs/tareas/gates-cerrados.md`.
  La sección «Siguiente paso» se cambia con `dcl siguiente-paso --texto "…" --decide David`. En un proyecto consumidor
  se usa el lanzador de dcl-os con `--cwd <checkout principal>`.

**Formato de la línea de un gate.** Para que el panel y `dcl estado` lo clasifiquen sin adivinar, el gate declara
tres campos opcionales dentro de su bloque en `TASKS.md`:

- `Tipo: humano (merge|tag|release|despliegue|cliente)` si espera una decisión de una persona, o
  `Tipo: verificacion` si espera evidencia de una comprobación.
- `Dueño: David`, `Dueño: Mantenedor` o `Dueño: QA`.
- `Abierto: AAAA-MM-DD` (fecha de apertura, de la que sale la antigüedad en días) o `Abierto: vX.Y` (versión a la
  que pertenece, de la que sale el agrupado por versión).

Un gate sin `Tipo:` sale como `sin_declarar` con su aviso: nunca se clasifica por palabras del texto. Un campo
ausente sale `desconocido` con su motivo. Las líneas antiguas se migran solo cuando se editen. Ejemplo:
`- [ ] **V02-VERIFY: Lector de pantalla.** Tipo: verificacion. Dueño: QA. Abierto: 2026-11-24. **Pendiente, sin evidencia:** ...`

## 8. Sesiones de trabajo (un día por proyecto)

Cada sesión de trabajo empieza y termina con su snapshot, para que la siguiente retome sin releer el historial.

- **Al empezar:** `abrir-sesion` (o `./dcl hoy --proyecto <id>`) lee `SNAPSHOT.md`, el estado de git y la siguiente tarea de `TASKS.md`, y propone el primer paso. No cambia archivos sin confirmación.
- **Al terminar:** `cerrar-sesion` reescribe `SNAPSHOT.md` con hechos: dónde quedó, próximo paso, bloqueos, decisiones pendientes de David, lo verificado y lo no verificado, y los comandos para retomar. Después valida con `dcl doc-check` (regla R7).
- **Commit:** el snapshot se commitea con `commit-flow`, nunca por el propio skill de sesión.
- **Sin datos de sesión en el snapshot:** nada de credenciales, ni contenido de conversaciones.

## 9. Eventos de sesión (capa declarada)

En puntos fijos del protocolo, el agente anota un evento con el emisor del kit. Los eventos son
archivos JSONL por sesión en `.dcl/eventos/`, fuera de Git; el estado de planta los lee junto con
lo que sale de git y de los archivos, y lo derivado prevalece sobre lo declarado.

| Punto | Quién lo emite | Evento |
|---|---|---|
| Abrir la sesión | `abrir-sesion` | `sesion_inicio` (imprime el id de la sesión) |
| Empezar cada intento de una tarea | `implement-task` | `tarea_inicio` con `--tarea` e `--intento` |
| Entre pasos de una tarea larga (unos 10 minutos sin eventos) | `implement-task` | `latido` |
| Terminar o detener una tarea | `implement-task` | `tarea_fin` con `--resultado` |
| Terminar una revisión | `qa-review` | `revision_fin` con `--resultado` (`aprobada`, `rechazada` o `parcial`) |
| Cerrar la sesión | `cerrar-sesion` | `sesion_fin` con `--intento 1` |

```bash
python3 .dcl/dcl.py evento <tipo> --proyecto <id> --herramienta <herramienta> --rol <rol> --tarea <idtarea|-> [--sesion <idsesion>] ...
```

- `--tarea` es obligatorio: el id de `TASKS.md` o `-` explícito para «sin tarea». Una sesión de
  trabajo con un evento declarado `-` lleva el aviso `sin tarea` en el estado.
- `--herramienta` es obligatorio y lo informa quien ejecuta la sesión: el emisor nunca la infiere.
  El skill indica los valores admitidos (los del schema `dcl.evento/1`).
- El emisor sin `--root` busca la raíz del proyecto hacia arriba (`.dcl/config.json`, o `.git`);
  desde un subdirectorio escribe en la raíz. Un evento inválido no se escribe y sale con código 1;
  un fallo de entorno sale con código 2.
- **La telemetría no bloquea el trabajo.** Si el comando falla o el proyecto tiene un
  `.dcl/dcl.py` anterior sin `evento`, el skill continúa y anota el hueco: en `SNAPSHOT.md`
  («Verificado y no verificado») o en el informe. Un hueco es un dato visible, no un impedimento.
- `commit-flow` no emite eventos: su protocolo lo regula la regla de commits.
- El evento no sustituye la ficha de evidencia: la referencia con `--ref-evidencia`, y solo con una
  ruta relativa dentro del repositorio.
- Comprobar un archivo: `python3 .dcl/dcl.py evento-check <archivo.jsonl>`.

### Tarea y etapa de la sesión (procedimiento disponible)

Estado: **obligatorio desde ADR 0027 (D4)**. El runner emite las etapas de los agentes que ejecuta; la sesión que David inicia declara su tarea y su etapa con `abrir-sesion`.

Al empezar, la sesión declara su tarea (`--tarea`, id de `TASKS.md`, o `-` si no hay tarea) y su etapa:
`plan`, `arquitectura`, `implementacion`, `qa`, `correccion`, `validacion` o `commit`. Sin tarea no hay etapa que registrar.
Cada skill o agente registra la etapa que le corresponde con el emisor de etapas del kit:

```bash
python3 .dcl/dcl.py etapa --proyecto <id> --version <vX.Y> --tarea <idtarea> --etapa <etapa> --rol <rol> --herramienta <herramienta> --sesion <idsesion> --resultado <resultado> --fuente declarada
```

- `--fuente` va siempre como `declarada`. La CLI no admite `observada`: el registro de git lo escribe el emisor, no un agente.
- `--intento` 2 a 6 solo en `correccion`; 4 a 6 requieren autorización del Director según el runner. `--resultado` usa los valores del contrato `contracts/etapa.schema.json`.
- Si el comando falla, el skill continúa y anota el hueco, igual que con los eventos.
- Regla de `qa-review` (vigente con la obligatoriedad): sin registro previo de `implementacion` o `qa` para la tarea, no se emite `revision_fin`. El panel marca esa etapa como «sin registro de etapa».

### Vínculo de ciclo de remediación (ADR 0009, ADR 0027)

El vínculo explícito de QA, corrección y commits se registra en `.dcl/remediaciones/` con el contrato `dcl.remediacion/1` (ADR 0009). ADR 0027 (D4) lo hace obligatorio con el runner como único emisor; antes era procedimiento disponible: un hueco de emisión no cambia el resultado de la tarea ni bloquea el ciclo. Los registros sin vínculo no se asignan retroactivamente y las acciones nunca eligen un ciclo por inferencia.

Antes de usar un ciclo, ejecuta `remediacion-check`. Solo si pasa, consulta `remediacion-abierto --proyecto <id> --tarea <idtarea>`. Si el check detecta datos inválidos, no emitas otra acción; deja el aviso visible. Si el check pasa y la consulta indica que no hay ciclo abierto, QA no aprobada puede abrir uno; un resultado QA aprobado sin ciclo no emite registro. QA aprobada cierra el ciclo abierto. Una QA no aprobada cierra el anterior y abre el siguiente, en ese orden y con la misma tarea y sesión. Constructor puede vincular su corrección solo al ciclo abierto que consultó. `commit-flow` registra el SHA por cada tarea/ciclo abierto asociado al commit, con `--sesion -`.

El comando se invoca como `python3 .dcl/dcl.py remediacion <accion>`; la lectura usa `remediacion-abierto`. Si el kit instalado aún no incluye estos subcomandos, o cualquier emisión falla, el skill continúa y anota «vínculo de ciclo no emitido» en su informe. No se cambia el resultado, no se infiere el enlace y no se inventa una sesión.

## Comprobación automática

`dcl doc-check` falla si: una versión *Publicada* conserva su cola en `TASKS.md` o hay IDs
repetidos; una *Publicada* desde la versión configurada no tiene su sección en `ARCHIVES.md`
o su índice enlaza a un encabezado inexistente; un ADR tiene un estado no permitido; un plan
o una verificación omite una sección obligatoria. `dcl gate-report` lista los gates vencidos.
