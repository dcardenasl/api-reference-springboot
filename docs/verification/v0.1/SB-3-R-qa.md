# Informe de QA de tarea

## Veredicto: FAIL

**Tarea:** SB-3-R  
**Revisión:** 1  
**Baseline revisado:** `2bac487c097c561fd88654555a2e8961d9b4cb89..0e708ab9618416e1edc8fc7867bec65a92c14f87`  
**Alcance:** Autenticación, ciclo de refresh token, errores de seguridad y creación inicial de admin en los archivos incluidos en el diff.

### Contexto recibido

- Plan y aceptación: SB-3-R, plan `docs/plan/2026-12-22-v0.1-implementacion.md`; criterios C1–C3.
- Diff y baseline: diff entregado por el runner para el SHA revisado `0e708ab9618416e1edc8fc7867bec65a92c14f87`, desde el baseline `2bac487c097c561fd88654555a2e8961d9b4cb89`.
- Contexto adicional del entorno QA: paquete DCL y salidas adjuntas por el runner. No se ejecutaron comandos en esta revisión.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | Login entrega access y refresh tokens; credenciales incorrectas, desconocidas o inactivas producen el mismo 401; los errores 401 y 403 son problem details y el 401 incluye `WWW-Authenticate: Bearer`. | `AuthControllerTest.loginReturnsAccessAndRefreshTokensWithoutAToken` comprueba `$.access_token`, `$.refresh_token`, `$.token_type` y `$.expires_in` (`src/test/java/com/dcardenasl/apireference/auth/AuthControllerTest.java:52-63`). `AuthControllerTest.badUnknownAndInactiveCredentialsGiveTheSame401` comprueba 401, cabecera Bearer, tipo problem y compara el cuerpo de credenciales incorrectas y desconocidas (`:67-91`); `AuthServiceTest.wrongUnknownAndInactiveCredentialsRaiseTheSameError` cubre contraseña incorrecta, usuario desconocido e inactivo (`src/test/java/com/dcardenasl/apireference/auth/AuthServiceTest.java:131-145`). **Defecto:** el controlador exige autenticación para `/api/v1/auth/logout`, pero la aceptación dice que logout revoca el token y devuelve 204; la prueba del 204 usa un access token (`AuthControllerTest.logoutWithAccessTokenIs204WithNoBody`, `src/test/java/com/dcardenasl/apireference/auth/AuthControllerTest.java:104-114`). Cualquier logout sin access token recibe 401 debido a la regla general de seguridad (`src/main/java/com/dcardenasl/apireference/common/SecurityConfig.java:40-43`). | FAIL | sí |
| C2 | Refresh rota el token, reutilizarlo revoca la familia, logout revoca y devuelve 204; solo se almacena el hash. | `AuthServiceTest.refreshRotatesTheTokenWithinTheSameFamily` comprueba token distinto, revocación del anterior, misma familia y ausencia del token en los hashes almacenados (`src/test/java/com/dcardenasl/apireference/auth/AuthServiceTest.java:163-178`). `reusingARotatedTokenRevokesTheWholeFamily` comprueba que la familia queda revocada (`:181-192`). `logoutRevokesTheFamilyAndTheTokenStopsWorking` comprueba revocación y rechazo posterior (`:223-234`); `AuthControllerTest.logoutWithAccessTokenIs204WithNoBody` comprueba 204 y cuerpo vacío (`src/test/java/com/dcardenasl/apireference/auth/AuthControllerTest.java:104-114`). `loginIssuesAJwtAndAnOpaqueRefreshTokenAndStoresOnlyItsHash` comprueba que se persiste SHA-256 hexadecimal y no el valor del token (`src/test/java/com/dcardenasl/apireference/auth/AuthServiceTest.java:112-130`). **Defecto:** logout no está disponible sin un access token, como demuestra `AuthControllerTest.logoutWithoutAccessTokenIs401` (`src/test/java/com/dcardenasl/apireference/auth/AuthControllerTest.java:96-101`); la ruta se protege por defecto (`src/main/java/com/dcardenasl/apireference/common/SecurityConfig.java:40-43`). | FAIL | sí |
| C3 | Sin usuarios, la aplicación crea el admin a partir de `ADMIN_EMAIL` y `ADMIN_PASSWORD`; un `JWT_SECRET` de menos de 32 caracteres impide el arranque. | `BootstrapTest.withNoUsersItCreatesTheAdminFromTheEnvironment` verifica email normalizado, rol admin, estado activo y contraseña codificada (`src/test/java/com/dcardenasl/apireference/auth/BootstrapTest.java:35-52`). `aSecretUnder32CharactersStopsTheStartup` verifica fallo de contexto para 31 caracteres (`:82-88`). | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; salida del runner indica que el perfil completo cubrió la ejecución antes de QA. |
| `sh scripts/check.sh one AuthControllerTest` | 0 | PASS según la salida adjunta. |
| `sh scripts/check.sh one AuthServiceTest` | 0 | PASS según la salida adjunta. |
| `sh scripts/check.sh one BootstrapTest` | 0 | PASS según la salida adjunta. |

### Hallazgos

- **Bloqueante, C1.** `src/main/java/com/dcardenasl/apireference/common/SecurityConfig.java:40-43` aplica autenticación a `/api/v1/auth/logout` al dejarla bajo `anyRequest().authenticated()`. La propia prueba `AuthControllerTest.logoutWithoutAccessTokenIs401` confirma el rechazo. El Constructor debe permitir logout sin access token para que la ruta pueda revocar el refresh token y responder 204 conforme al criterio.
- **Bloqueante, C2.** `src/main/java/com/dcardenasl/apireference/common/SecurityConfig.java:40-43` exige un access token para logout, aunque el endpoint recibe el refresh token en el cuerpo. La prueba `AuthControllerTest.logoutWithoutAccessTokenIs401` confirma que sin access token no se alcanza la revocación. El Constructor debe ajustar la autorización de logout para que la revocación y respuesta 204 sean posibles con el refresh token.

## Observaciones no bloqueantes

- La aceptación menciona problem details para 401 y 403. `JwtSecurityTest.userTokenOnAnAdminRouteIs403ProblemWithoutChallenge` comprueba el formato 403, pero no pertenece a la prueba de aceptación de C1. No se observa un defecto en ese comportamiento del diff.

## Límites y gates pendientes

- No se ejecutaron comandos en esta revisión. Los códigos y resultados de Suites son los adjuntos por el runner.
- No se propusieron gates `Vxx-VERIFY`: los fallos identificados están dentro de criterios de aceptación y corresponden al Constructor.

C1: FAIL  
C2: FAIL  
C3: PASS

```json
{"dcl":"qa/1","veredicto":"FAIL","criterios":[{"id":"C1","resultado":"FAIL","responsable":"constructor","evidencia":"src/main/java/com/dcardenasl/apireference/common/SecurityConfig.java:40-43 exige autenticación en logout; AuthControllerTest.logoutWithoutAccessTokenIs401 confirma 401, por lo que la ruta no cumple el flujo de logout y 204 requerido.","accion":"Permitir que logout alcance el servicio con el refresh token y responda 204 conforme a la aceptación."},{"id":"C2","resultado":"FAIL","responsable":"constructor","evidencia":"src/main/java/com/dcardenasl/apireference/common/SecurityConfig.java:40-43 exige access token para logout; AuthControllerTest.logoutWithoutAccessTokenIs401 confirma que logout sin access token devuelve 401.","accion":"Ajustar la autorización de logout para que pueda revocar el refresh token y responder 204 sin requerir access token."},{"id":"C3","resultado":"PASS","responsable":"ninguno","evidencia":"BootstrapTest.withNoUsersItCreatesTheAdminFromTheEnvironment comprueba la creación del admin y BootstrapTest.aSecretUnder32CharactersStopsTheStartup comprueba fallo con secreto de 31 caracteres; salidas adjuntas del runner PASS.","accion":"ninguno"}],"hallazgos":[{"id":"H1","criterio":"C1","bloqueante":true,"responsable":"constructor","detalle":"src/main/java/com/dcardenasl/apireference/common/SecurityConfig.java:40-43 protege logout con autenticación obligatoria; permitir el logout basado en refresh token y devolver 204."},{"id":"H2","criterio":"C2","bloqueante":true,"responsable":"constructor","detalle":"src/main/java/com/dcardenasl/apireference/common/SecurityConfig.java:40-43 protege logout con autenticación obligatoria; permitir el logout basado en refresh token para que la revocación sea alcanzable."}]}
```
