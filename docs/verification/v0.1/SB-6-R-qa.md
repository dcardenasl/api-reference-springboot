## Veredicto: FAIL

**Tarea:** SB-6-R  
**Revisión:** inicial  
**Baseline revisado:** `b00c2772fcd658adc83ec272d0feb4b90ff7d84a..9cdce2b3ca0c55c4af56ebe622c472c275ebdd7f`  
**Alcance:** Operaciones de categorías y productos, incluida su validación, filtros, conflictos y auditoría.

### Contexto recibido

- Plan y aceptación: `docs/plan/2026-12-22-v0.1-implementacion.md`; criterios C1 y C2 del paquete.
- Diff y baseline: diff recibido para SB-6-R; baseline indicado por el paquete.
- Contexto adicional del entorno QA: ninguno. No se verificó el checkout ni el origen o destino del commit.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | The five category operations follow Annex A, with 409 on duplicate name or delete with products, and audit each write. | `CategoryTest`: `aDuplicateNameIs409` verifica HTTP 409; `deleteIs204AndADeleteWithProductsIs409` verifica 204 y 409; `createStoresAndAuditsTheCategory`, `updateChangesNameAndAuditsOnlyWhatChanged` y `deleteRemovesAndAuditsTheCategoryWithItsFields` verifican auditoría de cada escritura. Pero el diff guarda `description` sin recortarla en `CategoryRequests.Create` y `CategoryRequests.Update` (`src/main/java/com/dcardenasl/apireference/category/CategoryRequests.java:28` y `:37`); Annex A exige trim para texto. | FAIL | sí |
| C2 | The five product operations follow Annex A with filters, sort and search, 409 on duplicate sku, 422 unknown_reference, and audit each write. | `ProductTest`: `listPassesFiltersSortAndSearchAndKeepsThemInTheLinks` captura filtros, orden y búsqueda; `duplicateSkuIs409AndUnknownCategoryIs422OnCategoryId` verifica 409 y 422; `createAppliesDefaultsStoresAndAuditsTheProduct`, `updateChangesTheGivenFieldsAndAuditsOnlyWhatChanged` y `deleteRemovesAndAuditsTheProductWithItsFields` verifican auditoría. Pero el diff guarda `description` sin recortarla en `ProductRequests.Create` y `ProductRequests.Update` (`src/main/java/com/dcardenasl/apireference/product/ProductRequests.java:41` y `:62`); Annex A exige trim para texto. | FAIL | sí |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | PASS; el runner indica que el perfil completo cubrió la aceptación. |
| `sh scripts/check.sh one CategoryTest` | 0 | PASS según salida del runner. |
| `sh scripts/check.sh one ProductTest` | 0 | PASS según salida del runner. |

### Hallazgos

- **Bloqueante, C1.** `src/main/java/com/dcardenasl/apireference/category/CategoryRequests.java:28` y `src/main/java/com/dcardenasl/apireference/category/CategoryRequests.java:37`: los constructores recortan `name`, pero no `description`; espacios iniciales o finales se conservan en creación y actualización. **Impacto:** incumple el tratamiento de texto definido en Annex A. **Siguiente acción: el Constructor** debe recortar `description` en ambos cuerpos de solicitud y añadir aserciones que comprueben ese comportamiento.
- **Bloqueante, C2.** `src/main/java/com/dcardenasl/apireference/product/ProductRequests.java:41` y `src/main/java/com/dcardenasl/apireference/product/ProductRequests.java:62`: los constructores recortan `sku` y `name`, pero no `description`; espacios iniciales o finales se conservan en creación y actualización. **Impacto:** incumple el tratamiento de texto definido en Annex A. **Siguiente acción: el Constructor** debe recortar `description` en ambos cuerpos de solicitud y añadir aserciones que comprueben ese comportamiento.

## Observaciones no bloqueantes

- El paquete no incluye el contenido de Annex A. La comparación con sus reglas se limita a lo expresado por los criterios y al requisito de trim reflejado en el código de las solicitudes; no atribuyo al anexo detalles adicionales.

## Límites y gates pendientes

- QA no ejecutó comandos. Los tres comandos y códigos de salida de Suites son evidencia adjunta por el runner, no ejecuciones de esta revisión.
- Los criterios C1 y C2 fallan por los defectos citados; no se propone gate de verificación para esos puntos porque requieren corrección del Constructor. No se identifican otros puntos no verificados dentro de los criterios con la evidencia recibida.

C1: FAIL  
C2: FAIL

```json
{
  "dcl": "qa/1",
  "veredicto": "FAIL",
  "criterios": [
    {
      "id": "C1",
      "resultado": "FAIL",
      "responsable": "constructor",
      "evidencia": "CategoryTest.aDuplicateNameIs409 y deleteIs204AndADeleteWithProductsIs409 verifican los conflictos; las pruebas de create, update y delete capturan auditoría. Defecto: src/main/java/com/dcardenasl/apireference/category/CategoryRequests.java:28 y :37 no recorta description.",
      "accion": "Recortar description en Create y Update y añadir aserciones para espacios iniciales y finales."
    },
    {
      "id": "C2",
      "resultado": "FAIL",
      "responsable": "constructor",
      "evidencia": "ProductTest.listPassesFiltersSortAndSearchAndKeepsThemInTheLinks verifica filtros, orden y búsqueda; duplicateSkuIs409AndUnknownCategoryIs422OnCategoryId verifica conflictos; pruebas de create, update y delete capturan auditoría. Defecto: src/main/java/com/dcardenasl/apireference/product/ProductRequests.java:41 y :62 no recorta description.",
      "accion": "Recortar description en Create y Update y añadir aserciones para espacios iniciales y finales."
    }
  ],
  "hallazgos": [
    {
      "id": "H1",
      "criterio": "C1",
      "bloqueante": true,
      "responsable": "constructor",
      "detalle": "CategoryRequests conserva espacios en description al crear y actualizar; corregir ambas rutas y probar el recorte."
    },
    {
      "id": "H2",
      "criterio": "C2",
      "bloqueante": true,
      "responsable": "constructor",
      "detalle": "ProductRequests conserva espacios en description al crear y actualizar; corregir ambas rutas y probar el recorte."
    }
  ]
}
```
