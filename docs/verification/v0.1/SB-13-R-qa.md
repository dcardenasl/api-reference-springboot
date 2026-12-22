## Veredicto: PASS

**Tarea:** SB-13-R  
**Revisión:** primera revisión  
**Baseline revisado:** `15064e17077a5f477da7aca05a496acbd70f09f2..6222ccccc2e606d754c7c1fd9a302cc68710e24a`  
**Alcance:** Cambios de `UserRepository` y `LastAdminIT` para evitar interbloqueos entre refresh y cambios de administración.

### Contexto recibido

- Plan y aceptación: SB-13-R, plan `docs/plan/2026-12-22-v0.1-implementacion.md`.
- Diff y baseline: diff entregado para el SHA revisado `6222ccccc2e606d754c7c1fd9a302cc68710e24a`, desde el baseline inicial indicado.
- Contexto adicional del entorno QA: paquete limpio; sin `revision_previa`.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | `lockActiveAdmins` usa una consulta nativa con `FOR NO KEY UPDATE`, compatible con el `FOR KEY SHARE` del refresh, y las degradaciones se serializan. | `src/main/java/com/dcardenasl/apireference/user/UserRepository.java`: la consulta nativa filtra admins activos, ordena por `id` y termina en `for no key update`. `UserServiceTest`, ejecutado por `sh scripts/check.sh one UserServiceTest` (código 0 según el runner), pasó según `resultado_mecanico: PASS`. El código de la consulta demuestra el modo de bloqueo y el orden fijo; el paquete no incluye el contenido de la aserción de `UserServiceTest`. | PASS | no |
| C2 | `LastAdminIT` cubre refresh concurrente con degradación y eliminación; ninguno termina en 500 ni interbloqueado. | `src/test/java/com/dcardenasl/apireference/user/LastAdminIT.java`, `anAdminRefreshingWhileBeingDemotedNeitherDeadlocksNorFails` y `anAdminRefreshingWhileBeingDeletedNeitherDeadlocksNorFails`: ambas usan `assertRaceIsClean`. En esa prueba, `refresh.get(30, ...)` limita la espera y `isIn(200, 401)` acepta solo esos estados; `changed.get(30, ...)` limita la espera y `isEqualTo(200)` comprueba el cambio. El runner reporta `sh scripts/check.sh` con código 0 y `resultado_mecanico: PASS`. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS según el runner; perfil completo admitido antes de QA. |
| `sh scripts/check.sh one UserServiceTest` | 0 | PASS según el runner; se adjunta una advertencia de OpenJDK sobre class sharing. |

### Hallazgos

Ninguno.

## Observaciones no bloqueantes

- El paquete no adjunta el código de `UserServiceTest`, por lo que no permite citar una aserción concreta de esa prueba. La consulta nativa y el orden fijo sí están visibles en el diff, y el runner informa que la suite pasó.

## Límites y gates pendientes

- No ejecuté comandos ni pruebas. Las suites y sus códigos de salida son los informados por el runner.
- No propongo gates `Vxx-VERIFY`: los dos criterios de aceptación tienen evidencia suficiente en el diff y las salidas adjuntas.

C1: PASS  
C2: PASS

```json
{"dcl":"qa/1","veredicto":"PASS","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"src/main/java/com/dcardenasl/apireference/user/UserRepository.java: consulta nativa ordenada por id y terminada en for no key update; sh scripts/check.sh one UserServiceTest, código 0 según el runner y resultado_mecanico PASS.","accion":"ninguna"},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"src/test/java/com/dcardenasl/apireference/user/LastAdminIT.java: pruebas de refresh concurrente con degradación y eliminación; assertRaceIsClean limita las esperas y comprueba resultados 200/401 para refresh y 200 para el cambio. sh scripts/check.sh, código 0 según el runner y resultado_mecanico PASS.","accion":"ninguna"}],"hallazgos":[]}
```
