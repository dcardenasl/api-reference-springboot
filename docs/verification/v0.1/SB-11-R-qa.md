## Veredicto: FAIL

**Tarea:** SB-11-R  
**Revisión:** 1  
**Baseline revisado:** `4f1047d2c052b7869e34010eee4b7b852752348b..0edc9ee8bcb4234829d17d14b0b4050956d103c2`  
**Alcance:** criterios C1–C3 del paquete recibido.

### Contexto recibido

- Plan y aceptación: SB-11-R, defectos de la revisión de v0.1.
- Diff y baseline: diff incluido en el paquete; SHA revisado `0edc9ee8bcb4234829d17d14b0b4050956d103c2`.
- Contexto adicional del entorno QA: ninguno.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | PATCH con email vacío o en blanco responde 422 `invalid_format` en `email` y conserva el email almacenado. | `UserControllerTest`, prueba que contiene el bloque añadido en `src/test/java/com/dcardenasl/apireference/user/UserControllerTest.java:351` (línea aproximada por el hunk `+348`): las aserciones comprueban 422, campo `email` y código `invalid_format` para `""`, `" "` y `"   "`. No hay aserción de que el email almacenado se conserve. | FAIL | sí |
| C2 | La exportación CSV no omite ni repite productos al borrarse otro durante la ejecución; pagina por `(created_at, id)` después de la última fila, no por offset. | `ExportWorkerTest.theNextPageStartsAfterTheLastRowOfThePreviousOneNotAtAnOffset`, `src/test/java/com/dcardenasl/apireference/export/ExportWorkerTest.java:80–105` (líneas aproximadas por el hunk `+77`): verifica que la segunda llamada recibe `lastOfFirst` y que el CSV tiene 502 líneas. No simula el borrado concurrente; tampoco demuestra que la consulta real aplique el predicado de keyset. | FAIL | sí |
| C3 | Un job pendiente antes de un reinicio se completa con un worker nuevo que lee solo de la base de datos. | `ExportWorkerTest.aJobLeftPendingBeforeARestartIsCompletedByANewWorkerReadingOnlyTheDatabase`, `src/test/java/com/dcardenasl/apireference/export/ExportWorkerTest.java:108–127` (líneas aproximadas por los hunks `+77` y `+129`): construye otro `ExportWorker` y verifica `runOnce()`, el estado del job, la llamada al repositorio de productos y el CSV. Los repositorios son mocks; no se demuestra que el job pendiente se recupere desde la base de datos tras un reinicio. | FAIL | sí |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; el runner indica que quedó cubierto por el perfil completo. |
| `sh scripts/check.sh one UserControllerTest` | 0 | PASS; salida adjunta muestra el inicio de `UserControllerTest`. |
| `sh scripts/check.sh one ExportWorkerTest` | 0 | PASS; salida adjunta muestra salida del launcher y advertencia de OpenJDK. |

### Hallazgos

- **Bloqueante, C1.** `src/test/java/com/dcardenasl/apireference/user/UserControllerTest.java:351` (línea aproximada): la prueba comprueba el rechazo del email en blanco, pero no comprueba que el email almacenado permanezca sin cambios. Impacto: una parte expresa de la aceptación no queda demostrada. **Siguiente acción: el Constructor** debe añadir una aserción sobre el email almacenado tras el PATCH inválido.
- **Bloqueante, C2.** `src/test/java/com/dcardenasl/apireference/export/ExportWorkerTest.java:80` (línea aproximada): la prueba verifica el cursor de la segunda página y el tamaño del CSV, pero no incluye el borrado concurrente que promete el criterio ni comprueba el predicado de la consulta real. Impacto: la prueba no acredita que un borrado durante la exportación no cause omisiones o repeticiones. **Siguiente acción: el Constructor** debe añadir cobertura reproducible del caso de borrado y demostrar el avance por clave en la consulta.
- **Bloqueante, C3.** `src/test/java/com/dcardenasl/apireference/export/ExportWorkerTest.java:108` (línea aproximada): la prueba usa repositorios mockeados y proporciona el job mediante `claimNextPending()`; no demuestra que el nuevo worker recupere un job pendiente leyendo la base de datos. Impacto: la recuperación tras reinicio indicada por la aceptación no queda probada. **Siguiente acción: el Constructor** debe demostrar la recuperación desde la persistencia con un worker recién construido.

## Observaciones no bloqueantes

- Ninguna.

## Límites y gates pendientes

- No se ejecutaron comandos en esta revisión. Las suites y el perfil completo se registran según las salidas adjuntas del runner.
- El paquete incluye el diff, no el contenido completo de los archivos de prueba. Las ubicaciones de las aserciones señaladas se estiman desde los hunks del diff.
- Proponer `V01-VERIFY` para confirmar que el email queda intacto tras el PATCH inválido.
- Proponer `V02-VERIFY` para confirmar que el borrado concurrente no omite ni repite productos durante la exportación.
- Proponer `V03-VERIFY` para confirmar que un worker nuevo recupera un job pendiente desde la base de datos.

C1: FAIL  
C2: FAIL  
C3: FAIL

```dcl.qa/1
{"dcl":"qa/1","veredicto":"FAIL","criterios":[{"id":"C1","resultado":"FAIL","responsable":"constructor","evidencia":"src/test/java/com/dcardenasl/apireference/user/UserControllerTest.java:351 (línea aproximada): se asertan 422, campo email y invalid_format para emails en blanco, pero no que el email almacenado se conserve.","accion":"Añadir una aserción que compruebe que el email almacenado permanece sin cambios tras el PATCH inválido."},{"id":"C2","resultado":"FAIL","responsable":"constructor","evidencia":"src/test/java/com/dcardenasl/apireference/export/ExportWorkerTest.java:80 (línea aproximada): se comprueba el cursor de la siguiente página, pero no se simula el borrado concurrente ni se demuestra el predicado de keyset de la consulta real.","accion":"Añadir una prueba reproducible del borrado concurrente y comprobar el avance por (created_at, id) en la consulta."},{"id":"C3","resultado":"FAIL","responsable":"constructor","evidencia":"src/test/java/com/dcardenasl/apireference/export/ExportWorkerTest.java:108 (línea aproximada): los repositorios están mockeados y el job se entrega desde claimNextPending(); no se demuestra recuperación desde la base de datos.","accion":"Añadir una prueba que recupere el job pendiente desde la persistencia con un worker recién construido."}],"hallazgos":[{"id":"H1","criterio":"C1","bloqueante":true,"responsable":"constructor","detalle":"Falta comprobar que el email almacenado se conserva tras rechazar el PATCH con email vacío o en blanco."},{"id":"H2","criterio":"C2","bloqueante":true,"responsable":"constructor","detalle":"La prueba no cubre el borrado concurrente que promete la aceptación ni demuestra el predicado de keyset aplicado por la consulta real."},{"id":"H3","criterio":"C3","bloqueante":true,"responsable":"constructor","detalle":"La prueba usa repositorios mockeados y no demuestra que un worker recién construido recupere el job pendiente desde la base de datos."}]}
```
