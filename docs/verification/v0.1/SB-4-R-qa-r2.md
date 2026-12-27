# Informe de QA de tarea

## Veredicto: PASS

**Tarea:** SB-4-R  
**Revisión:** r2  
**Baseline revisado:** `16daaecc7e7e4192c334408726659a8d6dc2a633..1f9c4166d8ad10ce9294defb39a5d36944289821`  
**Alcance:** Auditoría: registro transaccional de cambios y consulta de entradas según los criterios C1 y C2.

### Contexto recibido

- Plan y aceptación: SB-4-R, plan `docs/plan/2026-12-22-v0.1-implementacion.md`.
- Diff y baseline: diff del paquete DCL; baseline inicial y SHA revisado indicados arriba.
- Contexto adicional del entorno QA: ninguno.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | AuditService records create, update and delete with before and after as Annex A.4 says, in the caller transaction, never with a password. | `AuditServiceTest.createHasNullBeforeAndTheCreatedFieldsAfter`: aserciones comprueban `before` nulo y los campos creados en `after`; `AuditServiceTest.updateKeepsOnlyChangedFieldsWithTheSameKeysInBothSides`: aserciones verifican solo campos cambiados en ambos lados, incluidos valores nulos; `AuditServiceTest.deleteHasTheRemovedFieldsBeforeAndNullAfter`: aserciones comprueban los campos eliminados en `before` y `after` nulo; `AuditServiceTest.aPasswordOrItsHashNeverReachesTheEntry`: aserciones rechazan contenido de contraseña/hash; `AuditServiceTest.writesJoinTheCallerTransactionAndNeverStartTheirOwn`: aserciones verifican `Propagation.MANDATORY` en los tres métodos. El diff implementa estos comportamientos en `AuditService`. | PASS | no |
| C2 | listAuditEntries and getAuditEntry are admin only, with the filters and sort of Annex A.6; there are no write routes. | `AuditControllerTest.withoutATokenBothRoutesAre401` y `aRegularUserGets403OnBothRoutes`: aserciones de estado y ausencia de interacciones con el servicio; `ascendingSortAndAllFiltersReachTheService`: aserciones del `ListQuery` y `AuditFilter` capturados; `aSortOutsideTheAllowedValuesIs422` e `invalidFiltersAre422WithFieldAndCode`: aserciones de validación; `theDefaultSortIsNewestFirstWithAnIdTiebreak`: aserción del orden y desempate; `thereAreNoWriteRoutes`: aserción de estado 404/405 para POST, PUT, PATCH y DELETE. `AuditController` aplica `@PreAuthorize("hasRole('ADMIN')")`. | PASS | no |

### Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; perfil completo cubierto por el runner antes de QA. |
| `sh scripts/check.sh one AuditServiceTest` | 0 | PASS; salida adjunta con advertencia de OpenJDK. |
| `sh scripts/check.sh one AuditControllerTest` | 0 | PASS; salida adjunta muestra inicialización de MockMvc y respuestas 404/405 para rutas de escritura. |

### Hallazgos

Ninguno.

## Observaciones no bloqueantes

Ninguna.

## Límites y gates pendientes

- No ejecuté comandos; las suites y sus códigos de salida se informan según las salidas adjuntas por el runner.
- No quedan puntos de aceptación sin evidencia directa; no se propone gate `Vxx-VERIFY`.

C1: PASS  
C2: PASS

```json
{"dcl":"qa/1","veredicto":"PASS","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"AuditServiceTest: createHasNullBeforeAndTheCreatedFieldsAfter, updateKeepsOnlyChangedFieldsWithTheSameKeysInBothSides, deleteHasTheRemovedFieldsBeforeAndNullAfter, aPasswordOrItsHashNeverReachesTheEntry y writesJoinTheCallerTransactionAndNeverStartTheirOwn; las aserciones prueban los cambios before/after, la exclusión de contraseña y Propagation.MANDATORY. sh scripts/check.sh one AuditServiceTest: código 0, PASS.","accion":"ninguna"},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"AuditControllerTest: withoutATokenBothRoutesAre401, aRegularUserGets403OnBothRoutes, ascendingSortAndAllFiltersReachTheService, aSortOutsideTheAllowedValuesIs422, invalidFiltersAre422WithFieldAndCode, theDefaultSortIsNewestFirstWithAnIdTiebreak y thereAreNoWriteRoutes; sus aserciones comprueban acceso, filtros, orden, entradas inválidas y ausencia de rutas de escritura. sh scripts/check.sh one AuditControllerTest: código 0, PASS.","accion":"ninguna"}],"hallazgos":[]}
```
