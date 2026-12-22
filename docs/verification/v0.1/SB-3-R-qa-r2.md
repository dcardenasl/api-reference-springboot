## Veredicto: PASS

**Tarea:** SB-3-R  
**Revisión:** 2  
**Baseline revisado:** `2bac487c097c561fd88654555a2e8961d9b4cb89..adf6f4a3d56baefa16693619e6f6fbc28a1a228c`  
**Alcance:** Autenticación y emisión de tokens, rotación y revocación de refresh tokens, errores de seguridad y creación inicial del admin.

### Contexto recibido

- Plan y aceptación: SB-3-R, plan `docs/plan/2026-12-22-v0.1-implementacion.md`; criterios C1–C3 según la matriz del runner.
- Diff y baseline: diff recibido para el cambio desde `2bac487c097c561fd88654555a2e8961d9b4cb89` hasta el SHA revisado `adf6f4a3d56baefa16693619e6f6fbc28a1a228c`.
- Contexto adicional del entorno QA: revisión correctiva 2. La revisión previa registró H1 y H2 por requerir access token en logout. El diff actual permite explícitamente las rutas de auth, incluido logout, sin autenticación en `SecurityConfig`; las pruebas recibidas comprueban logout sin token de acceso y respuesta 204. No se reabren criterios PASS previos: no hay evidencia de regresión en sus rutas o conducta.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | Login devuelve access y refresh tokens; credenciales incorrectas, desconocidas o inactivas producen el mismo 401; 401 y 403 son problem details y el 401 incluye `WWW-Authenticate: Bearer`. | `AuthControllerTest.loginReturnsAccessAndRefreshTokensWithoutAToken`: aserciones `status().isOk()`, `jsonPath("$.access_token")`, `jsonPath("$.refresh_token")`, `jsonPath("$.token_type")` y `jsonPath("$.expires_in")`. `AuthControllerTest.badUnknownAndInactiveCredentialsGiveTheSame401`: aserciones `status().isUnauthorized()`, `header().string("WWW-Authenticate", "Bearer")`, content type problem y cuerpos iguales para credenciales malas y desconocidas; `AuthServiceTest.wrongUnknownAndInactiveCredentialsRaiseTheSameError` cubre credenciales malas, desconocidas e inactivas con `BadCredentialsException` y el mismo mensaje. `JwtSecurityTest.userTokenOnAnAdminRouteIs403ProblemWithoutChallenge` comprueba 403 problem details sin challenge; `JwtSecurityTest.invalidTokenIs401ProblemWithBearerChallenge` comprueba 401 problem details con challenge. Salidas adjuntas: `AuthControllerTest` código 0, PASS; perfil completo `sh scripts/check.sh` código 0. | PASS | no |
| C2 | Refresh rota el token; reutilizarlo revoca la familia; logout revoca y devuelve 204; solo se almacena el hash. | `AuthServiceTest.refreshRotatesTheTokenWithinTheSameFamily`: comprueba token distinto, token anterior revocado, familia conservada y hash del nuevo token. `AuthServiceTest.reusingARotatedTokenRevokesTheWholeFamily`: comprueba que la reutilización produce 401 y ambos tokens de la familia quedan revocados. `AuthServiceTest.logoutRevokesTheFamilyAndTheTokenStopsWorking`: comprueba revocación y rechazo del refresh posterior. `AuthServiceTest.loginIssuesAJwtAndAnOpaqueRefreshTokenAndStoresOnlyItsHash`: compara el hash persistido con `AuthService.hash(refreshToken)` y comprueba que no coincide con el token. `AuthControllerTest.logoutWithOnlyTheRefreshTokenIs204WithNoBody`: aserciones 204, cuerpo vacío y llamada al servicio. Salidas adjuntas: `AuthServiceTest` código 0, PASS; `AuthControllerTest` código 0, PASS; perfil completo `sh scripts/check.sh` código 0. | PASS | no |
| C3 | Sin usuarios, la aplicación crea el admin desde `ADMIN_EMAIL` y `ADMIN_PASSWORD`; un `JWT_SECRET` de menos de 32 caracteres impide el arranque. | `BootstrapTest.withNoUsersItCreatesTheAdminFromTheEnvironment`: comprueba email normalizado, rol ADMIN, usuario activo y contraseña codificada que verifica con el valor configurado. `BootstrapTest.aSecretUnder32CharactersStopsTheStartup`: comprueba que el contexto falla con secreto de 31 caracteres. Salidas adjuntas: `BootstrapTest` código 0, PASS; perfil completo `sh scripts/check.sh` código 0. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; perfil completo ejecutado por el runner. |
| `sh scripts/check.sh one AuthControllerTest` | 0 | PASS. |
| `sh scripts/check.sh one AuthServiceTest` | 0 | PASS. |
| `sh scripts/check.sh one BootstrapTest` | 0 | PASS. |

### Hallazgos

- H1 (revisión previa, C1): resuelto. `SecurityConfig` permite `/api/v1/auth/logout` junto con las demás rutas de auth; `AuthControllerTest.logoutWithOnlyTheRefreshTokenIs204WithNoBody` comprueba 204 sin access token.
- H2 (revisión previa, C2): resuelto. La revocación de logout basada en refresh token se alcanza sin access token; la prueba anterior comprueba la respuesta 204 y la llamada al servicio.
- No hay hallazgos bloqueantes nuevos.

## Observaciones no bloqueantes

- Ninguna.

## Límites y gates pendientes

- No ejecuté comandos. Los códigos y resultados indicados corresponden a las salidas adjuntas por el runner.
- Los criterios C1–C3 cuentan con pruebas y salidas adjuntas; no quedan puntos de aceptación sin verificar ni gates `Vxx-VERIFY` pendientes.

C1: PASS  
C2: PASS  
C3: PASS

```json
{"dcl":"qa/1","veredicto":"PASS","criterios":[{"id":"C1","resultado":"PASS","responsable":"ninguno","evidencia":"AuthControllerTest.loginReturnsAccessAndRefreshTokensWithoutAToken comprueba tokens y campos de respuesta; AuthControllerTest.badUnknownAndInactiveCredentialsGiveTheSame401 y AuthServiceTest.wrongUnknownAndInactiveCredentialsRaiseTheSameError comprueban errores uniformes; JwtSecurityTest comprueba 401/403 problem details y challenge. Salidas adjuntas PASS.","accion":"ninguno"},{"id":"C2","resultado":"PASS","responsable":"ninguno","evidencia":"AuthServiceTest.refreshRotatesTheTokenWithinTheSameFamily, reusingARotatedTokenRevokesTheWholeFamily, logoutRevokesTheFamilyAndTheTokenStopsWorking y loginIssuesAJwtAndAnOpaqueRefreshTokenAndStoresOnlyItsHash comprueban rotación, revocación y hash; AuthControllerTest.logoutWithOnlyTheRefreshTokenIs204WithNoBody comprueba 204 sin access token. Salidas adjuntas PASS.","accion":"ninguno"},{"id":"C3","resultado":"PASS","responsable":"ninguno","evidencia":"BootstrapTest.withNoUsersItCreatesTheAdminFromTheEnvironment comprueba la creación del admin; BootstrapTest.aSecretUnder32CharactersStopsTheStartup comprueba fallo con secreto de 31 caracteres. Salida adjunta PASS.","accion":"ninguno"}],"hallazgos":[{"id":"H1","criterio":"C1","bloqueante":true,"responsable":"constructor","detalle":"Resuelto: SecurityConfig permite logout sin access token y AuthControllerTest.logoutWithOnlyTheRefreshTokenIs204WithNoBody comprueba 204." ,"estado":"resuelto"},{"id":"H2","criterio":"C2","bloqueante":true,"responsable":"constructor","detalle":"Resuelto: logout puede revocar usando el refresh token sin access token; AuthControllerTest.logoutWithOnlyTheRefreshTokenIs204WithNoBody comprueba la respuesta y la llamada al servicio.","estado":"resuelto"}]}
```
