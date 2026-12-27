## Veredicto: PASS

**Tarea:** SB-6-R  
**Revisión:** 2 (correctiva)  
**Baseline revisado:** `b00c2772fcd658adc83ec272d0feb4b90ff7d84a..66646ad25753603d0b5d3bc0fb553a62b0b90b15`  
**Alcance:** Las cinco operaciones de categorías y productos; validación, filtros, orden, búsqueda, conflictos y auditoría de escrituras.

### Contexto recibido

- Plan y aceptación: SB-6-R, plan `docs/plan/2026-12-22-v0.1-implementacion.md`.
- Diff y baseline: diff entregado por el runner; SHA revisado `66646ad25753603d0b5d3bc0fb553a62b0b90b15`.
- Contexto adicional del entorno QA: revisión previa con dos hallazgos bloqueantes sobre el recorte de `description`. El diff actual incorpora `trim(description)` en Create y `trimPatch(description)` en Update para ambas entidades.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | The five category operations follow Annex A, with 409 on duplicate name or delete with products, and audit each write. | `CategoryTest.aDuplicateNameIs409`: aserciones `status().isConflict()` y tipo `conflict`; `deleteIs204AndADeleteWithProductsIs409`: aserciones `status().isNoContent()` y `status().isConflict()`; `ServiceRules.createWithATakenNameIsA409WithoutAuditEntry` y `deleteWithProductsIs409AndDeletesNothing`: comprueban conflicto y ausencia de auditoría. `createStoresAndAuditsTheCategory`, `updateChangesNameAndAuditsOnlyWhatChanged` y `deleteRemovesAndAuditsTheCategoryWithItsFields` verifican las llamadas de auditoría. `CategoryTest.descriptionIsTrimmedOnCreateAndUpdate` comprueba `description()` recortada en Create y Update. Código: `CategoryRequests.java:28` y `CategoryRequests.java:37` recortan el campo en ambos cuerpos. Salida adjunta: `sh scripts/check.sh one CategoryTest`, código 0, PASS. | PASS | no |
| C2 | The five product operations follow Annex A with filters, sort and search, 409 on duplicate sku, 422 unknown_reference, and audit each write. | `ProductTest.listPassesFiltersSortAndSearchAndKeepsThemInTheLinks`: comprueba búsqueda, sort, filtros capturados y enlace; `duplicateSkuIs409AndUnknownCategoryIs422OnCategoryId`: comprueba 409 y 422 `unknown_reference`. `ServiceRules.createAppliesDefaultsStoresAndAuditsTheProduct`, `updateChangesTheGivenFieldsAndAuditsOnlyWhatChanged` y `deleteRemovesAndAuditsTheProductWithItsFields` verifican auditoría. `ProductTest.descriptionIsTrimmedOnCreateAndUpdate` comprueba `description()` recortada en Create y Update. Código: `ProductRequests.java:41` y `ProductRequests.java:62` recortan el campo en ambos cuerpos. Salida adjunta: `sh scripts/check.sh one ProductTest`, código 0, PASS. | PASS | no |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; el paquete indica que el perfil completo quedó cubierto por esta salida. |
| `sh scripts/check.sh one CategoryTest` | 0 | PASS. |
| `sh scripts/check.sh one ProductTest` | 0 | PASS. |

### Hallazgos

- **H1, resuelto; C1.** La revisión previa reportó que `CategoryRequests` no recortaba `description` al crear y actualizar. El diff actual aplica `trim(description)` y `trimPatch(description)`, y `CategoryTest.descriptionIsTrimmedOnCreateAndUpdate` comprueba ambos casos.
- **H2, resuelto; C2.** La revisión previa reportó que `ProductRequests` no recortaba `description` al crear y actualizar. El diff actual aplica `trim(description)` y `trimPatch(description)`, y `ProductTest.descriptionIsTrimmedOnCreateAndUpdate` comprueba ambos casos.

## Observaciones no bloqueantes

Ninguna.

## Límites y gates pendientes

- QA no ejecutó comandos. Los códigos y resultados de Suites son evidencia adjunta del runner.
- No quedan puntos de aceptación sin verificar; no se propone gate `Vxx-VERIFY`.

C1: PASS  
C2: PASS

```json
{
  "dcl": "qa/1",
  "veredicto": "PASS",
  "criterios": [
    {
      "id": "C1",
      "resultado": "PASS",
      "responsable": "ninguno",
      "evidencia": "CategoryTest.aDuplicateNameIs409 y deleteIs204AndADeleteWithProductsIs409 comprueban los conflictos; ServiceRules comprueba auditoría de las tres escrituras. CategoryTest.descriptionIsTrimmedOnCreateAndUpdate comprueba el recorte. CategoryRequests.java:28 y :37 implementan el recorte; sh scripts/check.sh one CategoryTest, código 0, PASS.",
      "accion": "ninguno"
    },
    {
      "id": "C2",
      "resultado": "PASS",
      "responsable": "ninguno",
      "evidencia": "ProductTest.listPassesFiltersSortAndSearchAndKeepsThemInTheLinks comprueba filtros, orden y búsqueda; duplicateSkuIs409AndUnknownCategoryIs422OnCategoryId comprueba los errores indicados; ServiceRules comprueba auditoría de las escrituras. ProductTest.descriptionIsTrimmedOnCreateAndUpdate comprueba el recorte. ProductRequests.java:41 y :62 implementan el recorte; sh scripts/check.sh one ProductTest, código 0, PASS.",
      "accion": "ninguno"
    }
  ],
  "hallazgos": [
    {
      "id": "H1",
      "criterio": "C1",
      "bloqueante": true,
      "responsable": "constructor",
      "detalle": "Resuelto: CategoryRequests recorta description en Create y Update; la prueba descriptionIsTrimmedOnCreateAndUpdate lo comprueba.",
      "estado": "resuelto"
    },
    {
      "id": "H2",
      "criterio": "C2",
      "bloqueante": true,
      "responsable": "constructor",
      "detalle": "Resuelto: ProductRequests recorta description en Create y Update; la prueba descriptionIsTrimmedOnCreateAndUpdate lo comprueba.",
      "estado": "resuelto"
    }
  ]
}
```
