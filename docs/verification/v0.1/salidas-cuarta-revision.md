# Resumen de salidas: cuarta revisión de v0.1

Resumen versionado de las salidas que sustentan la cuarta revisión de `docs/verification/v0.1.md`. Las salidas completas
quedan en el registro de la sesión de QA; aquí solo se resumen códigos, conteos y hallazgos.

- **Baseline revisado:** `15064e1..d423b023803005c38c4b4b521819def57f3afa17` (HEAD `d423b023803005c38c4b4b521819def57f3afa17`).
- **Cambio revisado:** corrección de H4 (interbloqueo entre refresh y cambios de admin): `lockActiveAdmins` pasa de
  `FOR UPDATE` a `FOR NO KEY UPDATE` (consulta nativa) en `user/UserRepository.java`. Pruebas nuevas en `LastAdminIT`:
  refresh frente a degradación y refresh frente a borrado, cinco rondas cada una.

## Salidas

| Salida | Código | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` (perfil completo, ejecutado por QA) | 0 | Surefire: 234 tests, 0 errores, 0 fallos, 0 skipped. |
| `sh scripts/check.sh verify` (registro del runner) | 0 | Informes failsafe del mismo árbol: 13 tests (`ApplicationIT` 1, `AuditServiceIT` 3, `ExportWorkerIT` 5, `LastAdminIT` 3, `UserPatchIT` 1), 0 errores, 0 fallos, 0 skipped. |
| `package` (registro del runner) | 0 | `BUILD SUCCESS`; jar `api-reference-0.0.1-SNAPSHOT.jar` construido. |
| `run.sh` de conformidad (registro del runner) | 0 | `run: 5 passed, 0 failed` en las cinco suites (auditoria, auth, catalogo, exportacion, rbac). |
| Arranque de la app (registro del runner) | n/a | `Started ApiReferenceApplication`. |

## Pruebas relevantes

- `LastAdminIT.anAdminRefreshingWhileBeingDemotedNeitherDeadlocksNorFails`: pasa (5 rondas).
- `LastAdminIT.anAdminRefreshingWhileBeingDeletedNeitherDeadlocksNorFails`: pasa (5 rondas).
- `LastAdminIT.twoConcurrentMutualDemotionsLeaveOneAdminAndAnswer409ToTheOther`: pasa.

## Hallazgos

- **H4 corregido.** El interbloqueo entre el refresh de un admin y su degradación o borrado queda cubierto por las
  pruebas de concurrencia. Razonamiento: `FOR NO KEY UPDATE` sigue serializando dos degradaciones, y no entra en
  conflicto con el `FOR KEY SHARE` que toma el `INSERT` del refresh nuevo.
- **Límite:** la regresión no se ha demostrado negativa: no consta que la prueba falle sobre el código anterior a
  `d423b02`. Gate abierto: `V01-VERIFY-INTERBLOQUEO`.
