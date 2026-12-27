## Veredicto: PASS

**Tarea:** SB-7-R  
**Revisión:** 1  
**Baseline revisado:** `3384d5191fed09fee959b4422f0d983dbdedb4c4..907b16b432ba9c7a60ccbc35fb6161c6ff998bf2`  
**Alcance:** Exportación asíncrona: creación y acceso a jobs, descarga de resultados, worker programado, CSV y fallo de jobs obsoletos.

### Contexto recibido

- Plan y aceptación: SB-7-R, plan [v0.1](docs/plan/2026-12-22-v0.1-implementacion.md); criterios C1 y C2 del paquete.
- Diff y baseline: diff de la tarea desde `3384d5191fed09fee959b4422f0d983dbdedb4c4` hasta el SHA revisado `907b16b432ba9c7a60ccbc35fb6161c6ff998bf2`.
- Contexto adicional del entorno QA: ninguno.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | POST products/exports responde 202 con Location; un job solo es visible para su propietario o un admin; el resultado responde 409 hasta que el job tenga éxito. | `src/test/java/com/dcardenasl/apireference/export/ExportControllerTest.java`: `creatingAnExportAnswers202WithTheJobAndItsLocation` comprueba `status().isAccepted()` y `header().string("Location", ...)`; `theOwnerReadsTheJobAsANonAdmin` comprueba respuesta 200 del propietario; `anAdminReadsAnyJobWithTheAdminFlag` verifica que el servicio recibe `true` para admin; `aJobOfSomeoneElseIsA404` comprueba 404; `theResultIs409UntilTheJobSucceeded` comprueba 409. `src/test/java/com/dcardenasl/apireference/export/ExportServiceTest.java`: `aJobIsVisibleToItsOwnerAndToAnAdminOnly` verifica acceso del propietario y admin y 404 para otro usuario; `theResultIs409WhilePendingOrRunning` verifica 409 en ambos estados. El código aplica la visibilidad en `ExportService.java` y el 409 antes de devolver el CSV. | PASS | no |
| C2 | Un worker programado reclama jobs pendientes con SKIP LOCKED, escribe el CSV RFC 4180 del Anexo A.6 y marca como fallidos los jobs running obsoletos. | `src/test/java/com/dcardenasl/apireference/export/ExportWorkerTest.java`: `theClaimQueryLocksTheOldestPendingJobAndSkipsLockedRows` comprueba SQL nativo, orden, límite y `for update skip locked`; `aTickClaimsAPendingJobMarksItRunningAndStoresTheCsv` comprueba el job procesado y el CSV; `theStaleQueryOnlyTouchesRunningJobsStartedBeforeTheCutoff` comprueba estado y cutoff; `theWorkerIsScheduled` comprueba `@Scheduled`; `theCsvHasTheExactHeaderCrlfEndsAndNoBom`, `fieldsWithCommasQuotesOrLineBreaksAreQuotedWithDoubledQuotes` y `everyRowEndsWithCrlfIncludingTheLast` comprueban formato CSV. El perfil completo adjunto terminó con código 0. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; perfil completo cubierto por el runner. |
| `sh scripts/check.sh one ExportControllerTest` | 0 | PASS; salida adjunta muestra inicio y finalización de `ExportControllerTest`. |
| `sh scripts/check.sh one ExportWorkerTest` | 0 | PASS; salida adjunta muestra fragmento de traza del launcher y advertencia de OpenJDK; código 0. |

### Hallazgos

- Ninguno.

## Observaciones no bloqueantes

- Ninguna.

## Límites y gates pendientes

- No ejecuté comandos en esta revisión. Las suites y el perfil completo se registran según las salidas adjuntas por el runner.
- No quedan puntos de aceptación sin verificar; no se propone gate `Vxx-VERIFY`.

C1: PASS  
C2: PASS

```json
{"dcl":"qa/1","veredicto":"PASS","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"src/test/java/com/dcardenasl/apireference/export/ExportControllerTest.java: pruebas creatingAnExportAnswers202WithTheJobAndItsLocation, theOwnerReadsTheJobAsANonAdmin, anAdminReadsAnyJobWithTheAdminFlag, aJobOfSomeoneElseIsA404 y theResultIs409UntilTheJobSucceeded; ExportServiceTest.java: aJobIsVisibleToItsOwnerAndToAnAdminOnly y theResultIs409WhilePendingOrRunning. Aserciones de 202, Location, autorización y 409; salida del runner para sh scripts/check.sh one ExportControllerTest: código 0.","accion":"ninguno"},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"src/test/java/com/dcardenasl/apireference/export/ExportWorkerTest.java: theClaimQueryLocksTheOldestPendingJobAndSkipsLockedRows, aTickClaimsAPendingJobMarksItRunningAndStoresTheCsv, theStaleQueryOnlyTouchesRunningJobsStartedBeforeTheCutoff, theWorkerIsScheduled, theCsvHasTheExactHeaderCrlfEndsAndNoBom, fieldsWithCommasQuotesOrLineBreaksAreQuotedWithDoubledQuotes y everyRowEndsWithCrlfIncludingTheLast. Las aserciones cubren SKIP LOCKED, procesamiento, stale, programación y formato CSV; salida del runner para sh scripts/check.sh one ExportWorkerTest y sh scripts/check.sh: código 0.","accion":"ninguno"}],"hallazgos":[]}
```
