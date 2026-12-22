# Informe de QA de tarea

## Veredicto: PASS

**Tarea:** SB-11-R  
**Revisión:** 2  
**Baseline revisado:** `4f1047d2c052b7869e34010eee4b7b852752348b..9f56efee26acc842e069c3fdc0fcb5f516991e6f`  
**Alcance:** criterios C1–C3 del paquete recibido.

### Contexto recibido

- Plan y aceptación: `docs/plan/2026-12-22-v0.1-implementacion.md`; criterios C1–C3.
- Diff y baseline: diff del paquete para `4f1047d2c052b7869e34010eee4b7b852752348b..9f56efee26acc842e069c3fdc0fcb5f516991e6f`.
- Contexto adicional del entorno QA: revisión correctiva 2. Se contrastaron los hallazgos H1–H3 de la revisión previa contra la corrección recibida.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | PATCH con email vacío o en blanco responde 422 `invalid_format` en `email` y conserva el email almacenado. | `sh scripts/check.sh one UserControllerTest` (código 0, PASS, según runner). `UserControllerTest` comprueba 422, campo `email` y código `invalid_format` para `""`, `" "` y `"   "`; `UserPatchIT.aBlankEmailIs422AndTheStoredEmailIsKept` repite esas aserciones y comprueba tras cada PATCH que `users.findById(...).getEmail()` es igual al email almacenado. | PASS | no |
| C2 | La exportación CSV pagina por `(created_at, id)` después de la última fila y no omite ni repite productos si se elimina otro durante la ejecución. | `sh scripts/check.sh one ExportWorkerTest` (código 0, PASS, según runner). `ExportWorkerTest.theNextPageStartsAfterTheLastRowOfThePreviousOneNotAtAnOffset` comprueba que la segunda consulta usa como cursor la última fila anterior y que el CSV contiene 502 líneas. `ExportWorkerIT.deletingARowAlreadyReadNeverSkipsOrRepeatsAProductOnTheNextPage` comprueba el orden con empate de `created_at`, elimina una fila ya leída y luego elimina la fila cursor; las aserciones `containsExactly(...)` verifican los productos de las páginas siguientes. `ProductService.exportFilter` aplica las comparaciones por `createdAt` y, en empate, por `id`. | PASS | no |
| C3 | Un job pendiente antes de un reinicio se completa con un worker recién construido que lee el job desde la base de datos. | `sh scripts/check.sh one ExportWorkerTest` (código 0, PASS, según runner). `ExportWorkerTest.aJobLeftPendingBeforeARestartIsCompletedByANewWorkerReadingOnlyTheDatabase` crea un `ExportWorker` nuevo, comprueba que `runOnce()` procesa un job y verifica la llamada a `markSucceeded` con el CSV. `ExportWorkerIT.aJobLeftPendingBeforeARestartIsCompletedByANewWorkerReadingOnlyTheDatabase` guarda el job pendiente en la base de datos, construye un worker nuevo y comprueba `runOnce() == 1`, estado `SUCCEEDED` y resultado con el producto. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh && sh scripts/check.sh one UserControllerTest && sh scripts/check.sh one ExportWorkerTest` | 0 | PASS según el paquete de salidas del runner. |
| `sh scripts/check.sh` | 0 | PASS según el paquete de salidas del runner; perfil completo admitido antes de QA. |
| `sh scripts/check.sh one UserControllerTest` | 0 | PASS; salida adjunta del runner. |
| `sh scripts/check.sh one ExportWorkerTest` | 0 | PASS; salida adjunta del runner. |

### Hallazgos

- Ninguno. Los hallazgos previos H1, H2 y H3 quedan resueltos: el diff incorpora comprobación de persistencia del email, una prueba de paginación con borrados y una prueba de recuperación desde PostgreSQL con un worker recién construido.

## Observaciones no bloqueantes

- La prueba de integración `ExportWorkerIT` demuestra el borrado y el avance por clave directamente mediante `ProductService`; la prueba unitaria del worker verifica que pase como cursor la última fila de la página anterior.

## Límites y gates pendientes

- No ejecuté comandos. Los códigos de salida y resultados de Suites son los adjuntos por el runner; el perfil completo `sh scripts/check.sh` figura con código 0.
- No propongo gates `Vxx-VERIFY`: los tres criterios de la matriz tienen evidencia directa en las pruebas recibidas.

C1: PASS  
C2: PASS  
C3: PASS

```dcl.qa/1
{"dcl":"qa/1","veredicto":"PASS","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"UserControllerTest y UserPatchIT.aBlankEmailIs422AndTheStoredEmailIsKept; las aserciones verifican 422, campo email, invalid_format y que el email persistido no cambia. El runner informa código 0 para sh scripts/check.sh one UserControllerTest.","accion":"ninguno"},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"ExportWorkerTest.theNextPageStartsAfterTheLastRowOfThePreviousOneNotAtAnOffset verifica el cursor de la página siguiente; ExportWorkerIT.deletingARowAlreadyReadNeverSkipsOrRepeatsAProductOnTheNextPage verifica las páginas tras borrar una fila leída y la fila cursor. ProductService.exportFilter compara createdAt y, en empate, id. El runner informa código 0 para sh scripts/check.sh one ExportWorkerTest.","accion":"ninguno"},{"id":"C3","resultado":"PASS","responsable":"ninguno","evidencia":"ExportWorkerTest.aJobLeftPendingBeforeARestartIsCompletedByANewWorkerReadingOnlyTheDatabase y ExportWorkerIT.aJobLeftPendingBeforeARestartIsCompletedByANewWorkerReadingOnlyTheDatabase construyen un worker nuevo y verifican el procesamiento y el resultado del job; la prueba de integración inicia con el job persistido como pendiente. El runner informa código 0 para sh scripts/check.sh one ExportWorkerTest.","accion":"ninguno"}],"hallazgos":[{"id":"H1","criterio":"C1","bloqueante":false,"responsable":"ninguno","detalle":"Resuelto: UserPatchIT comprueba que el email almacenado permanece igual después de cada PATCH inválido.","estado":"resuelto"},{"id":"H2","criterio":"C2","bloqueante":false,"responsable":"ninguno","detalle":"Resuelto: ExportWorkerIT cubre los borrados durante la paginación y comprueba los productos devueltos después de ellos.","estado":"resuelto"},{"id":"H3","criterio":"C3","bloqueante":false,"responsable":"ninguno","detalle":"Resuelto: ExportWorkerIT crea un worker nuevo y procesa un job pendiente persistido en la base de datos.","estado":"resuelto"}]}
```
