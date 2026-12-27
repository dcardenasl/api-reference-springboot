## Veredicto: FAIL

**Tarea:** SB-8-R  
**Revisión:** 1  
**Baseline revisado:** `ffee388fd7173145ea3a098392942188f9ddb1a5..b7dfcd0a31fd24a1ad96ba2b36c720f4527733a9`  
**Alcance:** Autenticación requerida para logout, respuestas ante tokens ausentes o inválidos y respuesta con token válido; visibilidad pública de rutas.

### Contexto recibido

- Plan y aceptación: SB-8-R, plan `docs/plan/2026-12-22-v0.1-implementacion.md`; matriz del runner con el criterio C1.
- Diff y baseline: diff recibido para `SB-8-R`; baseline inicial `ffee388fd7173145ea3a098392942188f9ddb1a5` y SHA revisado `b7dfcd0a31fd24a1ad96ba2b36c720f4527733a9`.
- Contexto adicional del entorno QA: ninguno.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | Logout sin access token responde 401 con problem details y `WWW-Authenticate: Bearer`, incluso con cuerpo válido o vacío; con token responde 204; solo health, login y refresh son públicos. | `LogoutSecurityTest.withoutATokenAndAValidBodyIs401Problem`, `LogoutSecurityTest.withoutATokenAndAnEmptyBodyIs401Problem` y `LogoutSecurityTest.withAnInvalidTokenIs401Problem`: aserciones de estado, header y problem details en `LogoutSecurityTest.java:47-52`; `LogoutSecurityTest.withATokenIs204`: estado y cuerpo vacío en `LogoutSecurityTest.java:84-85`. La configuración elimina logout de las rutas públicas en `SecurityConfig.java:39-43`. Sin embargo, el test no comprueba que health, login y refresh sigan públicos ni que las demás rutas estén protegidas: falta esa aserción en `LogoutSecurityTest.java:55-87`. | FAIL | sí |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; el runner indica que el perfil completo cubrió la aceptación. |
| `sh scripts/check.sh one LogoutSecurityTest` | 0 | PASS; el runner adjunta el arranque de Spring Boot y no informa errores. |

### Hallazgos

- **Bloqueante, C1.** Evidencia: `src/test/java/com/dcardenasl/apireference/auth/LogoutSecurityTest.java:55-87`. Las pruebas verifican logout, pero no demuestran la condición completa de visibilidad pública (“solo health, login y refresh”). La configuración observada lista esas tres rutas como públicas en `src/main/java/com/dcardenasl/apireference/common/SecurityConfig.java:39-43`, pero no hay una aserción que compruebe que estas rutas siguen siendo accesibles y que una ruta protegida requiere autenticación. **Impacto:** C1 no queda demostrado íntegramente por la prueba de aceptación declarada. **Siguiente acción: el Constructor** debe añadir aserciones que cubran esas condiciones de acceso.

## Observaciones no bloqueantes

- Ninguna.

## Límites y gates pendientes

- No ejecuté comandos; las suites se registran con los resultados adjuntos por el runner.
- Gate propuesto: `V0.1-VERIFY`, para verificar que health, login y refresh sean públicos y que las demás rutas requieran autenticación.

C1: FAIL

```json
{
  "dcl": "qa/1",
  "veredicto": "FAIL",
  "criterios": [
    {
      "id": "C1",
      "resultado": "FAIL",
      "responsable": "constructor",
      "evidencia": "src/test/java/com/dcardenasl/apireference/auth/LogoutSecurityTest.java:55-87: las pruebas cubren logout, pero no comprueban que solo health, login y refresh sean públicos.",
      "accion": "Añadir aserciones que verifiquen las rutas públicas indicadas y que una ruta protegida requiera autenticación."
    }
  ],
  "hallazgos": [
    {
      "id": "H1",
      "criterio": "C1",
      "bloqueante": true,
      "responsable": "constructor",
      "detalle": "La prueba de aceptación no demuestra la condición de visibilidad pública completa; añadir aserciones para las rutas permitidas y una ruta protegida."
    }
  ]
}
```
