# Informe de QA de tarea

## Veredicto: PASS

**Tarea:** SB-5-R  
**Revisión:** 1  
**Baseline revisado:** `3cf0e88a9f5bcc27ede55e7d499bda933b451695..4f3fbe5594c50565dcd53fb784fc27ad6def0e8d`  
**Alcance:** Usuarios, perfil propio, revocación de sesiones y control de acceso, según los criterios C1 y C2.

### Contexto recibido

- Plan y aceptación: [docs/plan/2026-12-22-v0.1-implementacion.md](docs/plan/2026-12-22-v0.1-implementacion.md), resumido en el paquete DCL.
- Diff y baseline: diff recibido para SB-5-R; baseline y SHA revisado declarados en el paquete.
- Contexto adicional del entorno QA: ninguno. El runner marca C1 y C2 como `resultado_mecanico: PASS`.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | The five admin user operations follow Annex A, forbid demoting, disabling or deleting oneself with 409, revoke refresh tokens and audit each write. | `UserServiceTest`: `anAdminCannotDemoteThemselves`, `anAdminCannotDeactivateThemselves` y `anAdminCannotDeleteThemselves` comprueban el conflicto 409. `changingThePasswordHashesItAndRevokesTheRefreshTokens`, `deactivatingAUserRevokesTheirRefreshTokensAndReactivatingDoesNot` y `deleteRevokesTheTokensRemovesTheUserAndAuditsItsFields` comprueban revocación y auditoría; `createAuditsTheNewUserWithoutAnyPassword` y `updateChangesTheFieldsStampsUpdatedAtAndAuditsOnlyWhatChanged` comprueban auditoría de creación y actualización. El código implementa las operaciones en `UserService`. La salida adjunta informa código 0 para `sh scripts/check.sh one UserServiceTest`. | PASS | no |
| C2 | users/me reads and updates the own profile; role, email or active are unknown fields; a wrong current_password is 422; user role gets 403 on admin routes. | `UserControllerTest`: `anyUserReadsTheirOwnProfileAndMeBeatsTheIdRoute` comprueba el GET y campos de respuesta; `aUserUpdatesTheirNameAndPassword` verifica la actualización y el request recibido; `roleEmailAndActiveAreUnknownFieldsOnMe` comprueba los tres campos con 422 y `unknown_field`; `aWrongCurrentPasswordIs422OnCurrentPassword` comprueba 422 e `invalid_value`; `aRegularUserGets403OnEveryAdminRoute` comprueba 403 en las rutas administrativas. La salida adjunta informa código 0 para `sh scripts/check.sh one UserControllerTest`. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; perfil completo cubierto por el runner antes de QA. |
| `sh scripts/check.sh one UserServiceTest` | 0 | PASS. |
| `sh scripts/check.sh one UserControllerTest` | 0 | PASS; salida adjunta muestra el contexto de Spring iniciado correctamente. |

### Hallazgos

- Ninguno.

## Observaciones no bloqueantes

- Ninguna.

## Límites y gates pendientes

- No ejecuté comandos; la revisión usa el diff y las salidas adjuntas por el runner. El perfil completo y las dos pruebas de aceptación constan con código 0.
- No quedan puntos de aceptación sin verificar; no se propone gate `Vxx-VERIFY`.

C1: PASS  
C2: PASS

```json
{"dcl":"qa/1","veredicto":"PASS","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"UserServiceTest: anAdminCannotDemoteThemselves, anAdminCannotDeactivateThemselves, anAdminCannotDeleteThemselves, changingThePasswordHashesItAndRevokesTheRefreshTokens, deactivatingAUserRevokesTheirRefreshTokensAndReactivatingDoesNot, deleteRevokesTheTokensRemovesTheUserAndAuditsItsFields, createAuditsTheNewUserWithoutAnyPassword y updateChangesTheFieldsStampsUpdatedAtAndAuditsOnlyWhatChanged; salida adjunta de `sh scripts/check.sh one UserServiceTest`, código 0.","accion":"Ninguna."},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"UserControllerTest: anyUserReadsTheirOwnProfileAndMeBeatsTheIdRoute, aUserUpdatesTheirNameAndPassword, roleEmailAndActiveAreUnknownFieldsOnMe, aWrongCurrentPasswordIs422OnCurrentPassword y aRegularUserGets403OnEveryAdminRoute; salida adjunta de `sh scripts/check.sh one UserControllerTest`, código 0.","accion":"Ninguna."}],"hallazgos":[]}
```
