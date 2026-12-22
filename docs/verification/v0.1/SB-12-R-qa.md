## Veredicto: PASS

**Tarea:** SB-12-R  
**Revisión:** primera  
**Baseline revisado:** `0a18762b728a7c318451d4ae273962ed5a880b4c..475961ed86ef1e0a7256bb924fd9bec69f0fa82b`  
**Alcance:** proteger el último administrador activo frente a degradación, desactivación o eliminación; prevenir fórmulas en las columnas de texto del CSV.

### Contexto recibido

- Plan y aceptación: SB-12-R, plan `docs/plan/2026-12-22-v0.1-implementacion.md`.
- Diff y baseline: diff entregado por el runner; commit revisado `475961ed86ef1e0a7256bb924fd9bec69f0fa82b`. El baseline indicado es `0a18762b728a7c318451d4ae273962ed5a880b4c`.
- Contexto adicional del entorno QA: paquete DCL recibido, sin contexto adicional.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | Degradar, desactivar o eliminar un administrador bloquea las filas de administradores activos con `FOR UPDATE`, las vuelve a leer y devuelve 409 si no quedaría ninguno; añadir `LastAdminIT` con dos degradaciones mutuas concurrentes. | `src/test/java/com/dcardenasl/apireference/user/UserServiceTest.java`, `demotingDeactivatingOrDeletingTheLastActiveAdminIs409`: las tres llamadas a `assertConflict` comprueban degradación, desactivación y eliminación con 409. `theAdminsAreLockedBeforeTheTargetIsRead`: `order.verify(users).lockActiveAdmins()` antes de `order.verify(users).findById(ana.getId())`. `src/test/java/com/dcardenasl/apireference/user/LastAdminIT.java`, `twoConcurrentMutualDemotionsLeaveOneAdminAndAnswer409ToTheOther`: aserciones de un resultado 200, uno 409 y exactamente un administrador activo. El runner informa `sh scripts/check.sh one UserServiceTest` con código 0 y PASS; el perfil completo `sh scripts/check.sh` también pasó con código 0. | PASS | no |
| C2 | Las columnas CSV `sku`, `name` y `description` reciben una comilla simple inicial si empiezan con `=`, `+`, `-`, `@`, tab o CR, antes del escape RFC 4180. | `src/test/java/com/dcardenasl/apireference/export/ProductCsvTest.java`, `aLeadingFormulaCharacterGetsASingleQuote`: aserción para `=`, `+`, `-`, `@` y tab. `aLeadingCrGetsTheQuoteBeforeTheRfc4180Quoting`: aserción para CR y el campo entrecomillado. `theQuoteComesBeforeTheCommaQuoting`: aserción para una fórmula con coma. `src/main/java/com/dcardenasl/apireference/export/ProductCsv.java`: `appendRows` usa `text` en las tres columnas; `text` antepone la comilla antes de llamar a `field`. El runner informa `sh scripts/check.sh one ProductCsvTest` con código 0 y PASS. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS, cubierto por el perfil completo; el runner informa integración completada. |
| `sh scripts/check.sh one UserServiceTest` | 0 | PASS. |
| `sh scripts/check.sh one ProductCsvTest` | 0 | PASS, sin salida. |

### Hallazgos

Ninguno.

## Observaciones no bloqueantes

Ninguna.

## Límites y gates pendientes

- No ejecuté comandos; las salidas y resultados de suites consignados son los adjuntos por el runner.
- No quedan puntos de aceptación sin verificar ni gates `Vxx-VERIFY` pendientes.

C1: PASS  
C2: PASS

```dcl.qa/1
{"dcl":"qa/1","veredicto":"PASS","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"src/test/java/com/dcardenasl/apireference/user/UserServiceTest.java, demotingDeactivatingOrDeletingTheLastActiveAdminIs409 y theAdminsAreLockedBeforeTheTargetIsRead; src/test/java/com/dcardenasl/apireference/user/LastAdminIT.java, twoConcurrentMutualDemotionsLeaveOneAdminAndAnswer409ToTheOther. El runner informa UserServiceTest y el perfil completo con código 0.","accion":"ninguna"},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"src/test/java/com/dcardenasl/apireference/export/ProductCsvTest.java, aLeadingFormulaCharacterGetsASingleQuote, aLeadingCrGetsTheQuoteBeforeTheRfc4180Quoting y theQuoteComesBeforeTheCommaQuoting. El runner informa ProductCsvTest con código 0.","accion":"ninguna"}],"hallazgos":[]}
```
