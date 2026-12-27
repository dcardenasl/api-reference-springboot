# Informe de QA de tarea

## Veredicto: PASS

**Tarea:** SB-8-R  
**Revisión:** 2  
**Baseline revisado:** `8e4176c050f8d55ee7b870caa8d947f737b6493d`  
**Alcance:** Autenticación requerida para logout, respuestas ante tokens ausentes o inválidos y respuesta con token válido; visibilidad pública de health, login y refresh y protección de otras rutas.

### Contexto recibido

- Plan y aceptación: `docs/plan/2026-12-22-v0.1-implementacion.md`; logout sin access token responde 401 con problem details y `WWW-Authenticate: Bearer`, incluso con cuerpo válido o vacío; con token responde 204; solo health, login y refresh son públicas.
- Diff y baseline: diff de SB-8-R recibido para `8e4176c050f8d55ee7b870caa8d947f737b6493d`.
- Contexto adicional del entorno QA: revisión correctiva 2; se contrastó el hallazgo H1 de la revisión previa.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | Logout sin access token responde 401 problem details con `WWW-Authenticate: Bearer`, incluso con cuerpo válido o vacío; con token responde 204; solo health, login y refresh son públicas. | `LogoutSecurityTest.withoutATokenAndAValidBodyIs401Problem`: `expectUnauthorized` comprueba 401, `WWW-Authenticate`, tipo de problem details y status; `verifyNoInteractions(service)`. `withoutATokenAndAnEmptyBodyIs401Problem` comprueba `{}` y cuerpo omitido con las mismas aserciones. `withATokenIs204` comprueba 204, cuerpo vacío y `service.logout("abc")`. `healthIsPublic` comprueba 200; `loginAndRefreshArePublic` comprueba 422 de validación; `anyOtherRouteRequiresAuthentication` comprueba 401 para `/api/v1/users` y `/api/v1/auth/me`. El diff de `SecurityConfig` deja públicas únicamente health, login y refresh. El runner adjunta `sh scripts/check.sh one LogoutSecurityTest` con código 0. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; perfil completo cubierto por el runner antes de QA. |
| `sh scripts/check.sh one LogoutSecurityTest` | 0 | PASS; salida adjunta muestra que `LogoutSecurityTest` inició y terminó correctamente. |

### Hallazgos

- H1, hallazgo de la revisión previa: resuelto. Las pruebas correctivas comprueban rutas públicas y rutas protegidas mediante `healthIsPublic`, `loginAndRefreshArePublic` y `anyOtherRouteRequiresAuthentication`. El diff añade esas aserciones y la salida adjunta del runner es PASS.

## Observaciones no bloqueantes

- Ninguna.

## Límites y gates pendientes

- No ejecuté comandos; los resultados indicados son los adjuntos por el runner.
- No quedan puntos de aceptación sin verificar; no se propone gate `Vxx-VERIFY`.

C1: PASS

```json
{
  "dcl": "qa/1",
  "veredicto": "PASS",
  "criterios": [
    {
      "id": "C1",
      "resultado": "PASS",
      "responsable": "ninguno",
      "evidencia": "LogoutSecurityTest.withoutATokenAndAValidBodyIs401Problem y withoutATokenAndAnEmptyBodyIs401Problem: expectUnauthorized comprueba status 401, WWW-Authenticate Bearer, content type problem+json, type y status; withATokenIs204 comprueba 204 y cuerpo vacío; healthIsPublic comprueba 200; loginAndRefreshArePublic comprueba 422 de validación; anyOtherRouteRequiresAuthentication comprueba 401. Salida adjunta: sh scripts/check.sh one LogoutSecurityTest, código 0.",
      "accion": "ninguno"
    }
  ],
  "hallazgos": [
    {
      "id": "H1",
      "criterio": "C1",
      "bloqueante": true,
      "responsable": "constructor",
      "detalle": "Hallazgo de la revisión previa resuelto: las pruebas ahora cubren rutas públicas y protegidas.",
      "estado": "resuelto"
    }
  ]
}
```
