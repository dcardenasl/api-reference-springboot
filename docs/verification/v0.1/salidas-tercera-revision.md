# Resumen de salidas: tercera revisión de v0.1

Resumen versionado de las salidas que sustentan la tercera revisión de `docs/verification/v0.1.md`. Las salidas completas
quedan en el registro de la sesión de QA; aquí solo se resumen códigos, conteos y hallazgos.

- **Baseline revisado:** `0f3c009..2516711` (HEAD `25167115015dbf004a5e22c5e3700e3368260ca7`).
- **Cambio revisado:** corrección O1 (último admin activo: bloqueo de admins en `UserService` y `UserRepository`) y
  O7 (neutralización de fórmulas en el CSV de exportación, `ProductCsv`). Contrato actualizado en `docs/spec` y CHANGELOG.

## Salidas

| Salida | Código | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` (perfil completo, ejecutado por QA) | 0 | Surefire: 234 tests, 0 errores, 0 fallos, 0 skipped. |
| `sh scripts/check.sh verify` (registro del runner, `check-verify.log`) | no registrado | Informes failsafe del mismo árbol: 11 tests (`ApplicationIT` 1, `AuditServiceIT` 3, `ExportWorkerIT` 5, `LastAdminIT` 1, `UserPatchIT` 1), 0 errores, 0 fallos, 0 skipped. Las trazas de pila del registro son pruebas esperadas (excepción provocada y secreto JWT corto). |
| `package` (registro del runner, `package.log`) | no registrado | El registro está vacío (0 bytes). Sin evidencia de empaquetado en esta revisión. |
| `run.sh` de conformidad (registro del runner, `conformance.log`) | no registrado | `run: 5 passed, 0 failed` en las cinco suites (auditoria, auth, catalogo, exportacion, rbac). La línea de código de salida no aparece en el registro. |
| Arranque de la app (registro del runner, `app.log`) | n/a | `Started ApiReferenceApplication`. Sin errores de arranque. |

## Pruebas nuevas relevantes

- `LastAdminIT.twoConcurrentMutualDemotionsLeaveOneAdminAndAnswer409ToTheOther`: dos degradaciones mutuas concurrentes dejan un admin y una respuesta 409. Pasa.
- `ProductCsvTest`: neutralización de fórmulas en sku, name y description. Pasa en el perfil completo.

## Hallazgo abierto

- **Interbloqueo potencial entre degradación de admin y refresh del mismo usuario.** `lockActiveAdmins` toma
  `FOR UPDATE` sobre la fila del admin. Un refresh concurrente de ese admin toma `FOR UPDATE` sobre su refresh token
  y después inserta un refresh nuevo, lo que exige `FOR KEY SHARE` sobre la fila del usuario. Ese bloqueo entra en
  conflicto con el `FOR UPDATE`. La degradación, al revocar las sesiones del usuario, espera el refresh token que el
  refresh retiene, y se forma un ciclo. PostgreSQL aborta una de las dos transacciones y la respuesta sale como 500.
  No está reproducido: no se ejecutó contra base de datos en esta revisión. Las pruebas existentes no cubren refresh
  concurrente con degradación ni con borrado.
