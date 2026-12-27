# api-reference-springboot: Roadmap

Este documento decide el orden y el alcance de las versiones. Lo gobierna el
[protocolo del roadmap](docs/protocols/protocolo-roadmap.md). David decide; quien trabaje aquí propone.

| | |
|---|---|
| Última revisión | 2026-12-27 |
| Última versión publicada | v0.2.0 (2026-12-27) |
| Próxima entrega | Por decidir (David) |

## Secuencia acordada

| Versión | Entrega | Estado | Depende de |
|---|---|---|---|
| v0.1 | Referencia Spring Boot que pasa la suite de conformidad | Publicada v0.1.0 | Nada |
| v0.2 | Reglas del contrato v0.2 e imagen de producción para la comparativa | Publicada v0.2.0 | v0.1 |

Estados permitidos: `Planificada` y `Publicada vX.Y.Z`. Los estados intermedios se leen en `TASKS.md`.

## Última entrega publicada

**v0.2.0 (2026-12-27):** Las reglas nuevas del contrato (solo se recortan los nombres; `q` de hasta 200 caracteres) y la imagen de producción. Detalle en [CHANGELOG.md](CHANGELOG.md), [ARCHIVES.md](ARCHIVES.md) y
[la verificación](docs/verification/v0.2.md).

## Reserva de futuras funcionalidades

Ideas sin versión ni compromiso. Una línea y el motivo.

- (vacío)

## Registro de cambios de alcance

Se añade una entrada por decisión, la más reciente arriba. No se borran las anteriores.
Usa la plantilla `entrada-registro.md`.

### 2026-12-27: Publicación de v0.2.0

- **Decisión:** David aprueba publicar `v0.2.0`: push de `dev`, PR a `main`, merge, tag y release.
- **Por qué ahora:** la comparativa mide las tres referencias en sus etiquetas publicadas.
- **Fuera de alcance:** la publicación de la spec `v0.2.0`, que sale con la comparativa.
- **Renumeración:** ninguna.
- **Entrevista:** sin entrevista nueva. Sin gates abiertos.

### 2026-12-27: v0.2 para la comparativa

- **Decisión:** David aprueba el plan `v0.2` de `api-reference-spec` (`docs/plan/2026-12-27-v0.2-implementacion.md`).
  Esta referencia cumple las reglas nuevas y entrega una imagen de producción.
- **Por qué ahora:** la comparativa necesita las tres apps iguales en comportamiento y ejecutables igual.
- **Fuera de alcance:** cambios de rendimiento pensados para la medición.
- **Renumeración:** ninguna.

### 2026-12-26: Publicación de v0.1.0

- **Decisión:** David aprueba publicar la referencia Spring Boot como repositorio público de `dcardenasl` con la etiqueta
  `v0.1.0`. El commit de release, el PR de `dev` a `main`, el merge y el tag se ejecutan uno a uno, con su aprobación.
- **Por qué ahora:** la v0.1 pasa la suite de conformidad y su verificación no tiene gates abiertos.
- **Fuera de alcance:** cambios de funcionalidad después de v0.1.0.
- **Renumeración:** ninguna.
- **Entrevista:** sin entrevista nueva. Sin gates abiertos.

### 2026-12-22: Creación del roadmap

- **Decisión:** primera secuencia acordada. v0.1 es la referencia en Spring Boot (v0.2 del programa api-reference),
  organizada por funcionalidad y con la cola en PostgreSQL. Plan: `docs/plan/2026-12-22-v0.1-implementacion.md`.
