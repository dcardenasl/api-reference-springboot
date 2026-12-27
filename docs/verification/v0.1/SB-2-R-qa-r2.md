# Informe de QA de tarea

## Veredicto: PASS

**Tarea:** SB-2-R  
**Revisión:** 2  
**Baseline revisado:** `c3b14c8a24cc42f1b4f4543ecd1bff285a50b167..10d38ade8bddf6393a7f728a83513d0776415dac`  
**Alcance:** Errores HTTP, JSON estricto, campos PATCH y respuestas/listados paginados de la tarea SB-2-R.

### Contexto recibido

- Plan y aceptación: SB-2-R, plan `docs/plan/2026-12-22-v0.1-implementacion.md`; criterios C1–C3 de la matriz del runner.
- Diff y baseline: diff de la tarea entregado por el runner; SHA revisado `10d38ade8bddf6393a7f728a83513d0776415dac`.
- Contexto adicional del entorno QA: revisión correctiva 2. El informe anterior marcó C1 y C2 como PASS y C3 como FAIL por posible desbordamiento al calcular `totalPages`. En el diff actual, `PageResponse.of` usa división y resto, y `PageResponseTest.totalPagesDoesNotOverflowNearLongMax` cubre ese límite.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | Errores `application/problem+json` según Annex A.2: 400 para JSON o content type incorrectos, 404 para ID de ruta no UUID, 422 con códigos de campo y 500 sin detalles. | `ErrorHandlingTest.malformedJsonIs400Problem`: asserts de estado 400, content type, `type`, `status` y ausencia de `errors`; `nonJsonContentTypeIs400NotUnsupportedMediaType`: estado 400, content type y `type`; `pathIdThatIsNotAUuidIs404`: estado 404, content type, `type` y `status`; `validationFailureIs422WithFieldCodes`: estado 422, content type, `type`, `status` y códigos `required`/`out_of_range`; `unexpectedExceptionIs500WithoutDetails`: estado 500, content type, `type`, `status`, ausencia de `errors` y ausencia de texto sensible. Salida del runner: `sh scripts/check.sh one ErrorHandlingTest`, código 0. | PASS | no |
| C2 | Campos desconocidos dan 422 `unknown_field`, no se convierten strings a números y PATCH distingue campo ausente de null. | `StrictJsonTest.unknownFieldIs422UnknownField`: asserts de estado 422, content type, `type`, campo `color` y código `unknown_field`; `stringIsNotCoercedToNumber`: asserts de estado 422, campos `price_cents`/`amount` y código `invalid_format`; `patchTellsAbsentFieldFromNull`: asserts de presencia para campo omitido y null explícito, además de `description_null`. El diff mantiene esa conducta en `JsonConfig.java` y `Patch.java`. Salida del runner: `sh scripts/check.sh one StrictJsonTest`, código 0. | PASS | no |
| C3 | `PageResponse` y parsing de consultas siguen Annex A.3: defaults, límites, sort con desempate por id, escape de q y links. | `PageResponseTest.defaultsAreFirstPageTwentyAndTheDefaultSort`: asserts de defaults, sort y `q`; `limitsAreEnforcedWithFieldAndCode`: asserts de límites y códigos; `sortAcceptsListedValuesWithIdTiebreak` y `sortBecomesSpringSortWithIdLast`: asserts de orden y desempate por `id`; `qEscapesLikeWildcardsAndIgnoresEmpty`: asserts de escape, normalización y límite; `metaAndLinksForAMiddlePage`, `firstAndLastPagesHaveNullNeighbours`, `emptyResultHasZeroPagesAndLastPointsToPageOne` y `serializedResponseFollowsAnnexShape`: asserts de metadatos y links. La corrección está en `PageResponse.java:35-36`, donde el techo se calcula mediante división y resto sin sumar al total; `PageResponseTest.totalPagesDoesNotOverflowNearLongMax` verifica `Long.MAX_VALUE`. Salida del runner: `sh scripts/check.sh one PageResponseTest`, código 0. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; perfil completo ejecutado por el runner. |
| `sh scripts/check.sh one ErrorHandlingTest` | 0 | PASS; suite focalizada ejecutada por el runner. |
| `sh scripts/check.sh one StrictJsonTest` | 0 | PASS; suite focalizada ejecutada por el runner. |
| `sh scripts/check.sh one PageResponseTest` | 0 | PASS; suite focalizada ejecutada por el runner. |

### Hallazgos

- **Ninguno.** El hallazgo previo H1 de C3 sobre el cálculo de páginas queda resuelto en esta revisión: el cálculo usa división y resto, y la suite cubre un total próximo a `Long.MAX_VALUE`.

## Observaciones no bloqueantes

- Ninguna.

## Límites y gates pendientes

- No se ejecutaron comandos en esta revisión. Los códigos de salida y resultados registrados corresponden a las salidas adjuntas por el runner.
- No quedan puntos de aceptación sin verificar ni se propone un gate `Vxx-VERIFY`.

C1: PASS  
C2: PASS  
C3: PASS

```json
{"dcl":"qa/1","veredicto":"PASS","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"ErrorHandlingTest.malformedJsonIs400Problem, nonJsonContentTypeIs400NotUnsupportedMediaType, pathIdThatIsNotAUuidIs404, validationFailureIs422WithFieldCodes y unexpectedExceptionIs500WithoutDetails; asserts de estado, content type, códigos y ausencia de detalles. Salida adjunta: sh scripts/check.sh one ErrorHandlingTest, código 0.","accion":"ninguno"},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"StrictJsonTest.unknownFieldIs422UnknownField, stringIsNotCoercedToNumber y patchTellsAbsentFieldFromNull; asserts de unknown_field, invalid_format y distinción entre ausente y null. Salida adjunta: sh scripts/check.sh one StrictJsonTest, código 0.","accion":"ninguno"},{"id":"C3","resultado":"PASS","responsable":"ninguno","evidencia":"PageResponseTest.defaultsAreFirstPageTwentyAndTheDefaultSort, limitsAreEnforcedWithFieldAndCode, sortAcceptsListedValuesWithIdTiebreak, qEscapesLikeWildcardsAndIgnoresEmpty, metaAndLinksForAMiddlePage y totalPagesDoesNotOverflowNearLongMax; asserts de defaults, límites, sort, escape, links y Long.MAX_VALUE. Corrección en PageResponse.java:35-36. Salida adjunta: sh scripts/check.sh one PageResponseTest, código 0.","accion":"ninguno"}],"hallazgos":[{"id":"H1","criterio":"C3","bloqueante":true,"responsable":"constructor","detalle":"Resuelto en esta revisión: PageResponse.java:35-36 calcula totalPages mediante división y resto sin desbordamiento; PageResponseTest.totalPagesDoesNotOverflowNearLongMax lo comprueba con Long.MAX_VALUE.","estado":"resuelto"}]}
```
