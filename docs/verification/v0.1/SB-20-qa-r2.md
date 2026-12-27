## Veredicto: FAIL

**Tarea:** SB-20  
**Revisión:** r2  
**Baseline revisado:** `001f719febc86f7e1e8cdeb395137e916559552e..6d983b0f4640b21cf989c2459350cbe554a07f24`  
**Alcance:** workflows de CI y publicación en `.github/`, y enlaces públicos en `README.md`.

### Contexto recibido

- Plan y aceptación: SB-20, CI de publicación y enlaces públicos; criterios C1 y C2.
- Diff y baseline: diff recibido del runner, desde `001f719febc86f7e1e8cdeb395137e916559552e` hasta `6d983b0f4640b21cf989c2459350cbe554a07f24`.
- Contexto adicional del entorno QA: paquete limpio; no se recibió `revision_previa`.

### Criterios de aceptación

| ID | Criterio | Evidencia directa | Resultado | Bloqueante |
|---|---|---|---|---|
| C1 | quality.yml runs on pull requests to main and by hand; release.yml runs on v* tags and by hand with a tag input, and creates the GitHub Release from the CHANGELOG. Pruebas: `python3 .dcl/dcl.py workflow-check`, `grep -q 'tag:' .github/workflows/release.yml`. | `python3 .dcl/dcl.py workflow-check` — código 0, PASS; la salida dice “el CI solo corre en PR a main y en tags”, pero no demuestra que `release.yml` permita ejecución manual con input `tag` ni que cree la Release usando CHANGELOG. `grep -q 'tag:' .github/workflows/release.yml` — código 0, PASS; solo comprueba la presencia de `tag:`. El diff muestra `release.yml:8-13` para tags y despacho manual con input, y `release.yml:24-40` para extraer notas de `CHANGELOG.md` y crear o actualizar la Release. Las pruebas adjuntas no comprueban esas partes del criterio; debe añadirse una aserción verificable que las cubra. | FAIL | sí |
| C2 | quality.yml runs the full gate (verify), and README links point to https://github.com/dcardenasl/api-reference-spec with no relative or placeholder URL. Pruebas: `grep -q 'check.sh verify' .github/workflows/quality.yml`. | `grep -q 'check.sh verify' .github/workflows/quality.yml` — código 0, PASS; comprueba el comando del gate en `quality.yml:22`. El diff muestra enlaces al repositorio público en `README.md:4`, `README.md:45` y `README.md:53`; no se adjuntó una aserción que compruebe todos los enlaces del README ni que descarte URLs relativas o placeholders. La prueba indicada solo comprueba el gate, por lo que no demuestra la parte de enlaces del criterio. Debe añadirse una aserción verificable para los enlaces. | FAIL | sí |

## Suites

| Comando | Código de salida | Resultado observado |
|---|---:|---|
| `sh scripts/check.sh` | 0 | Perfil completo de integración ejecutado por el runner antes de QA; la salida adjunta muestra pruebas de integración y Java 25. |
| `python3 .dcl/dcl.py workflow-check` | 0 | PASS; salida: “workflow-check: el CI solo corre en PR a main y en tags”. |
| `grep -q 'tag:' .github/workflows/release.yml` | 0 | PASS; sin salida. |
| `grep -q 'check.sh verify' .github/workflows/quality.yml` | 0 | PASS; sin salida. |

### Hallazgos

- **Bloqueante, C1.** Evidencia: `.github/workflows/release.yml:8-13` y `.github/workflows/release.yml:24-40`; el código implementa despacho manual con input y notas desde CHANGELOG, pero las pruebas adjuntas solo verifican el CI de PR/tags y que aparezca `tag:`. Impacto: las pruebas de aceptación no comprueban el despacho manual ni la creación de la Release a partir del CHANGELOG. **Siguiente acción: el Constructor** debe añadir aserciones que comprueben esos comportamientos.
- **Bloqueante, C2.** Evidencia: `README.md:4`, `README.md:45` y `README.md:53`; el diff muestra los enlaces públicos, pero la prueba adjunta solo comprueba `check.sh verify` en el workflow. Impacto: no hay una prueba adjunta que verifique que los enlaces del README apuntan al repositorio indicado y no contienen rutas relativas o URLs placeholder. **Siguiente acción: el Constructor** debe añadir una aserción para los enlaces del README.

## Observaciones no bloqueantes

- El diff recibido muestra `quality.yml` configurado para pull requests a `main` y despacho manual, y el job ejecuta `sh scripts/check.sh verify`.

## Límites y gates pendientes

- No se ejecutaron comandos en esta revisión. Las suites y sus códigos de salida corresponden a las salidas adjuntas por el runner.
- Gate propuesto: `V01-VERIFY`, para comprobar que las pruebas de C1 cubren despacho manual, input `tag` y creación de la Release desde CHANGELOG, y que las pruebas de C2 cubren todos los enlaces del README frente a URLs relativas o placeholder.

C1: FAIL  
C2: FAIL

```dcl.qa/1
{"dcl":"qa/1","veredicto":"FAIL","criterios":[{"id":"C1","resultado":"FAIL","responsable":"constructor","evidencia":" .github/workflows/release.yml:8-13 y .github/workflows/release.yml:24-40: el diff implementa despacho manual y notas desde CHANGELOG, pero las pruebas adjuntas solo verifican PR/tags y la presencia de tag:.","accion":"Añadir aserciones verificables para despacho manual con input tag y creación de la Release desde CHANGELOG."},{"id":"C2","resultado":"FAIL","responsable":"constructor","evidencia":"README.md:4, README.md:45 y README.md:53: los enlaces se ven en el diff, pero la única prueba adjunta comprueba el comando del gate en quality.yml.","accion":"Añadir una aserción que compruebe los enlaces del README y descarte URLs relativas o placeholder."}],"hallazgos":[{"id":"H1","criterio":"C1","bloqueante":true,"responsable":"constructor","detalle":"Las pruebas adjuntas no demuestran el despacho manual con input tag ni la creación de la GitHub Release desde CHANGELOG; ampliar las aserciones."},{"id":"H2","criterio":"C2","bloqueante":true,"responsable":"constructor","detalle":"La prueba adjunta no demuestra que los enlaces del README apunten al repositorio público indicado ni que no sean relativos o placeholder; añadir esa aserción."}]}
```
