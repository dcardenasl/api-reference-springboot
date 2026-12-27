## Veredicto: PASS

**Tarea:** SB-21  
**Revisión:** 1  
**Baseline revisado:** `42011a36aa750fba92f61a2c55c2e3b7a662de1e..2cf0aef3852a973a558eb5a3725286dab1a7cb2e`  
**Alcance:** Reglas de texto para productos y categorías y límite de `q` por puntos de código.

### Contexto recibido

- Plan y aceptación: SB-21, reglas nuevas del contrato; criterios C1 y C2.
- Diff y baseline: diff recibido entre el baseline indicado y el commit revisado `2cf0aef3852a973a558eb5a3725286dab1a7cb2e`.
- Contexto adicional del entorno QA: ninguno.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | Product and category description and product sku are validated and stored as sent (no stripping), so a sku with surrounding spaces is 422 invalid_format; names stay trimmed. | `src/test/java/com/dcardenasl/apireference/common/ContractRulesTest.java`, `skuWithSurroundingSpacesIsInvalidFormatAndNotStripped`: `assertThat(create.sku()).isEqualTo(" KB-001 ")` y la validación afirma un error `Pattern` en `sku`; `descriptionsAreKeptAsSentAndNamesStayTrimmed`: asserts de nombres recortados y descripciones conservadas para producto y categoría. `ProductRequests` y `CategoryRequests` conservan SKU y descripciones sin aplicar `strip()`. | PASS | no |
| C2 | `q` longer than 200 code points is 422 `too_long` and 200 is accepted. | `src/test/java/com/dcardenasl/apireference/common/ContractRulesTest.java`, `qOf200CodePointsIsAcceptedAndOf201IsTooLong`: afirma que 200 emojis se aceptan y que 201 produce `ApiException` con campo `q` y código `too_long`. `ListQuery.java` cuenta con `codePointCount(0, search.length())`. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; perfil completo ejecutado por el runner antes de QA. |
| `sh scripts/check.sh one ContractRulesTest` | 0 | PASS; salida adjunta informa Hibernate Validator 9.1.6.Final. |

### Hallazgos

- Ninguno.

## Observaciones no bloqueantes

- Ninguna.

## Límites y gates pendientes

- No se ejecutaron comandos durante esta revisión. Las salidas registradas corresponden a ejecuciones previas del runner.
- Ningún punto de aceptación quedó sin verificar; no se propone gate `Vxx-VERIFY`.

C1: PASS  
C2: PASS

```dcl.qa/1
{"dcl":"qa/1","veredicto":"PASS","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"src/test/java/com/dcardenasl/apireference/common/ContractRulesTest.java, skuWithSurroundingSpacesIsInvalidFormatAndNotStripped: assertThat(create.sku()).isEqualTo(\" KB-001 \") y validación de Pattern en sku; descriptionsAreKeptAsSentAndNamesStayTrimmed: asserts de descripciones conservadas y nombres recortados. El diff conserva SKU y descripciones sin strip().","accion":"ninguna"},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"src/test/java/com/dcardenasl/apireference/common/ContractRulesTest.java, qOf200CodePointsIsAcceptedAndOf201IsTooLong: asserts para 200 emojis aceptados y 201 con campo q y código too_long; src/main/java/com/dcardenasl/apireference/common/web/ListQuery.java cuenta puntos de código.","accion":"ninguna"}],"hallazgos":[]}
```
