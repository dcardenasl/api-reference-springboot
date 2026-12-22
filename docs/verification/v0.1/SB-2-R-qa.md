# Informe de QA de tarea

## Veredicto: FAIL

**Tarea:** SB-2-R  
**Revisión:** 1  
**Baseline revisado:** `c3b14c8a24cc42f1b4f4543ecd1bff285a50b167..975b76edba00b368fc85f8beecfdfc445f1dd6c7`  
**Alcance:** Errores HTTP y JSON estricto, campos PATCH y respuestas/listados paginados en el alcance entregado.

### Contexto recibido

- Plan y aceptación: `docs/plan/2026-12-22-v0.1-implementacion.md`, criterios C1–C3 del paquete.
- Diff y baseline: diff entregado por el runner; baseline y SHA final indicados arriba.
- Contexto adicional del entorno QA: paquete DCL y salidas del runner. No se ejecutaron comandos en esta revisión.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | Errores `application/problem+json` según Annex A.2: 400 para JSON o content type incorrectos, 404 para ID de ruta no UUID, 422 con códigos de campo, 500 sin detalles. | `ErrorHandlingTest.malformedJsonIs400Problem`: asserts de status 400, content type, tipo y ausencia de `errors`; `nonJsonContentTypeIs400NotUnsupportedMediaType`: status 400 y content type; `pathIdThatIsNotAUuidIs404`: status 404 y tipo; `validationFailureIs422WithFieldCodes`: status 422 y códigos; `unexpectedExceptionIs500WithoutDetails`: status 500, ausencia de errores y comprobaciones contra detalles sensibles. Runner informa `PASS`, código 0. | PASS | no |
| C2 | Campos desconocidos dan 422 `unknown_field`, no se convierten strings a números y PATCH distingue campo ausente de null. | `StrictJsonTest.unknownFieldIs422UnknownField`: asserts de status 422, campo `color` y código `unknown_field`; `stringIsNotCoercedToNumber`: asserts para `price_cents` y `amount`; `patchTellsAbsentFieldFromNull`: asserts de presencia y null explícito. Runner informa `PASS`, código 0. | PASS | no |
| C3 | `PageResponse` y parsing de consultas siguen Annex A.3: defaults, límites, sort con desempate por id, escape de q y links. | `PageResponseTest.defaultsAreFirstPageTwentyAndTheDefaultSort`: asserts de defaults y desempate; `limitsAreEnforcedWithFieldAndCode`: asserts de límites; `qEscapesLikeWildcardsAndIgnoresEmpty`: asserts de escape y longitud; `metaAndLinksForAMiddlePage`, `firstAndLastPagesHaveNullNeighbours` y `serializedResponseFollowsAnnexShape`: asserts de metadatos y links. Sin embargo, `PageResponse.of` calcula `totalPages` mediante suma susceptible de desbordamiento: [PageResponse.java](/Users/davidcardenas/Developer/api-reference/api-reference-springboot-worktrees/SB-2-R/src/main/java/com/dcardenasl/apireference/common/web/PageResponse.java:35). Debe calcular el techo sin que `total + perPage - 1` desborde. | FAIL | sí |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh && sh scripts/check.sh one ErrorHandlingTest && sh scripts/check.sh one StrictJsonTest && sh scripts/check.sh one PageResponseTest` | No indicado para esta cadena | El paquete enumera la cadena como comando de aceptación; no adjunta un código de salida para ella. |
| `sh scripts/check.sh` | 0 | PASS según salida adjunta: perfil completo admitido antes de QA. |
| `sh scripts/check.sh one ErrorHandlingTest` | 0 | PASS según salida adjunta. |
| `sh scripts/check.sh one StrictJsonTest` | 0 | PASS según salida adjunta. |
| `sh scripts/check.sh one PageResponseTest` | 0 | PASS según salida adjunta. |

### Hallazgos

- **Bloqueante, C3.** Evidencia: `src/main/java/com/dcardenasl/apireference/common/web/PageResponse.java:35` suma `total + query.perPage() - 1` antes de dividir. Para valores grandes de `total`, la suma puede desbordar y producir un `totalPages` incorrecto, afectando los metadatos y la generación de links. Siguiente acción: el Constructor debe calcular el techo de división sin desbordamiento y añadir cobertura del límite.

## Observaciones no bloqueantes

- Ninguna.

## Límites y gates pendientes

- Se revisó el código y las pruebas visibles en el diff, junto con las salidas adjuntas. No se ejecutaron comandos en esta revisión.
- El runner adjuntó el perfil completo con código 0 y las tres suites focalizadas con código 0; esos resultados se registran como evidencia del runner, no como ejecuciones de QA.
- Se propone el gate `V01-VERIFY` para revisar el cálculo de páginas y sus links con un total próximo a `Long.MAX_VALUE`, tras la corrección.

C1: PASS  
C2: PASS  
C3: FAIL

```json
{"dcl":"qa/1","veredicto":"FAIL","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"ErrorHandlingTest: malformedJsonIs400Problem, nonJsonContentTypeIs400NotUnsupportedMediaType, pathIdThatIsNotAUuidIs404, validationFailureIs422WithFieldCodes y unexpectedExceptionIs500WithoutDetails; asserts correspondientes de status, content type, códigos y ausencia de detalles. Salida del runner: sh scripts/check.sh one ErrorHandlingTest, código 0.","accion":"ninguno"},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"StrictJsonTest: unknownFieldIs422UnknownField, stringIsNotCoercedToNumber y patchTellsAbsentFieldFromNull; asserts de unknown_field, invalid_format y distinción ausente/null. Salida del runner: sh scripts/check.sh one StrictJsonTest, código 0.","accion":"ninguno"},{"id":"C3","resultado":"FAIL","responsable":"constructor","evidencia":"src/main/java/com/dcardenasl/apireference/common/web/PageResponse.java:35 suma total + query.perPage() - 1, que puede desbordar long y calcular mal total_pages y links para totales grandes. PageResponseTest.totalPagesIsCeiling no cubre ese límite.","accion":"Calcular el techo de división sin desbordamiento y añadir una prueba para total próximo a Long.MAX_VALUE."}],"hallazgos":[{"id":"H1","criterio":"C3","bloqueante":true,"responsable":"constructor","detalle":"El cálculo de totalPages puede desbordar long en PageResponse.java:35; corregirlo y cubrir el límite."}]}
```
