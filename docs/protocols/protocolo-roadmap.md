# Protocolo del roadmap

Cómo se mantiene `ROADMAP.md`: cómo entra una funcionalidad nueva, cómo se cambia el orden
y qué se actualiza en cada release. Complementa el [protocolo de trabajo](protocolo-trabajo.md)
y el [protocolo de release](protocolo-release.md). Derivado del proceso de GitCanvas.

## Quién decide

David decide el orden y el alcance. Quien trabaje en el proyecto (persona o agente) propone
con una recomendación y el motivo; nunca reordena, renumera ni amplía una entrega por
inferencia. Toda decisión queda escrita en el registro de cambios de alcance del roadmap el
mismo día en que se toma.

## Dónde vive cada cosa

| Documento | Responde a | Cambia cuando |
|---|---|---|
| Roadmap, tabla «Secuencia acordada» | Qué versión trae qué y en qué orden | Se decide un cambio de orden o alcance |
| Roadmap, «Reserva de futuras funcionalidades» | Ideas sin versión ni compromiso | Aparece una idea o se promueve |
| Roadmap, «Registro de cambios de alcance» | Por qué cambió algo | Cada decisión, sin borrar las anteriores |
| `docs/plan/<fecha>-vX.Y-implementacion.md` | Contrato, límites, casos y tareas de una versión | Al planificar esa versión |
| `docs/adr/` | Decisiones técnicas con consecuencias duraderas | Al aceptar una decisión |
| `TASKS.md` | Qué se ejecuta ahora y su evidencia | Durante la implementación |
| `docs/verification/vX.Y.md` | Qué se verificó y qué no | Al cerrar la implementación |

La tabla manda sobre el orden. Un plan de versión no puede contradecirla: si hace falta,
primero se cambia la tabla y se registra.

## Entrevista de objetivos (`grill-me`)

El roadmap no se redacta de memoria ni por inferencia: se deriva de una entrevista con David
usando el skill global `grill-me` (ver «Skills externos» en `CLAUDE.md`). El skill interroga un
plan o una decisión pregunta por pregunta, con una recomendación en cada una, hasta que no
quedan ramas sin resolver. La entrevista propone y David decide; nada se escribe en la tabla
sin su confirmación.

| Cuándo | Qué se entrevista | Resultado | Obligatoria |
|---|---|---|---|
| Roadmap inicial (proyecto nuevo o adoptado) | Objetivo del proyecto, para quién, qué resultado de negocio busca, cómo se mide, qué existe ya, qué falta, restricciones | Reserva ordenada y propuesta de las dos primeras versiones | Sí |
| Revisión del rumbo (cada release que cambie el objetivo, y la revisión mensual del Playbook G si el proyecto lo pide) | Qué cambió desde la última entrevista, qué se aprendió, qué funcionalidad sigue para dar continuidad y evolución | Reserva reordenada y próximas dos versiones confirmadas | No, pero recomendada cada 3 versiones |
| Promover una funcionalidad a versión | La pregunta, la decisión, el porqué ahora, el riesgo y lo que queda fuera (los campos de la entrada de registro) | Entrada de registro completa | Sí |
| Plan de una versión (carril L; M a criterio) | Contrato, límites, casos de borde, datos y permisos, criterio de aceptación, qué se verifica y cómo | Decisiones que llenan las 7 secciones del plan y la matriz de aceptación | Sí en L |

Reglas de la entrevista:

1. **Se prepara.** Quien entrevista lee primero el roadmap, el snapshot, las tareas abiertas y el
   código relevante. Lo que se puede responder leyendo el repositorio no se le pregunta a David.
2. **Una pregunta a la vez**, con la recomendación del entrevistador y su motivo.
3. **Termina con un resumen escrito** de lo decidido, lo descartado y lo que quedó abierto. Ese
   resumen va en el campo **Entrevista** de la entrada de registro (o en «Decisiones» del plan);
   no se crea un documento aparte.
4. **Lo abierto es un gate**, no se rellena con supuestos.
5. **Sin el skill:** en una herramienta donde `grill-me` no exista, se sigue el mismo
   procedimiento a mano (preparar, una pregunta con recomendación a la vez, resumen escrito).

## Estados de una funcionalidad

1. **Reserva.** Una línea y el motivo. Sin versión, sin plan, sin compromiso.
2. **Planificada.** Tiene fila en la tabla con su versión objetivo. Todavía sin plan técnico.
3. **En curso.** Tiene plan, cola en `TASKS.md` y alcance congelado.
4. **Implementada.** Está en `dev` con su verificación escrita. Aún sin publicar.
5. **Publicada.** La fila dice `Publicada vX.Y.Z`; ocurre en el commit de release.

La columna «Estado» de la tabla solo usa **Planificada** y **Publicada vX.Y.Z**. Los estados
intermedios se leen en `TASKS.md`.

## Añadir una funcionalidad

1. **Entra a Reserva** con una línea. No se coloca en la tabla de inmediato.
2. **Para promoverla a una versión** se entrevista a David con `grill-me` (sección anterior) y se responde por escrito, en una entrada del registro
   (plantilla `entrada-registro.md`):
   - **Pregunta:** qué se quiere resolver y para quién.
   - **Decisión:** en qué versión entra y qué queda fuera.
   - **Por qué ahora y por qué no antes o después:** dependencias y qué reutiliza.
   - **Riesgo:** superficie nueva (lectura de contenido ajeno, escrituras, red).
   - **Fuera de alcance:** lo que no se deduce de esta entrega.
   - **Renumeración:** qué números cambian, si alguno.
   - **Entrevista:** resumen de lo decidido con `grill-me`, lo descartado y lo abierto.
3. **Se toca la tabla** (fila nueva o ajustada) y la sección de dependencias de esa versión,
   en el mismo commit que el registro.
4. **Criterio de tamaño.** Una versión es una capacidad principal, útil y verificable por sí
   sola. Si necesita más de una, se divide en dos versiones.

## Cambiar el orden

- **Se puede reordenar** cualquier versión *Planificada*. Los números son objetivos de
  planificación y se confirman al preparar cada release.
- **No se reordena ni se amplía** una versión *En curso*, *Implementada* ni *Publicada*. Si
  surge algo nuevo durante la implementación, es una funcionalidad aparte: va a Reserva o a
  la siguiente versión, con su entrada de registro.
- Si se agota la cuota de Actions, el trabajo local aprobado puede continuar según el
  [protocolo de presupuesto de GitHub Actions](protocolo-minutos-actions.md).
- **Una dependencia manda sobre la preferencia.** Si A necesita B, B va antes de A.
- **Lectura antes que escritura, y menor riesgo antes que mayor.** Una operación que
  modifique datos ajenos no se adelanta sin sus guardias (recuperación, deshacer).
- Cada reordenamiento se registra con la misma plantilla de entrada.

## Agrupar trabajo en una publicación

1. **Conservar un corte publicable.** Registrar el alcance acordado, el SHA de referencia
   y los gates de la publicación pendiente. Mantener fuera de ese corte los commits
   de trabajo adicional hasta decidir su inclusión. El trabajo adicional lleva plan,
   tareas con IDs propios y criterios de aceptación. Puede quedar preparado sin número
   de versión, bajo «Versiones planificadas» en `TASKS.md`, con un encabezado de bloque.
2. **Decidir al fijar la candidata.** Si un bloque aprobado ya cumple su matriz, cuenta
   con QA y Validador y cumple los gates que le aplican para publicar, David puede
   aprobar que entre directamente en la release pendiente. Verificar el conjunto en el
   SHA resultante con el flujo de release. Si el bloque sigue pendiente cuando llega el
   turno de publicar, continúa por separado y se asigna a una publicación posterior.
   El corte acordado sigue sujeto a sus propios gates.
3. **Respetar la congelación.** Cambiar el alcance de una candidata congelada requiere
   una decisión explícita de David previa a la publicación. Registrar el motivo y el
   delta, verificar con QA y Validador y volver a fijar el alcance y el SHA. El contenido
   de una versión publicada queda fijado al tag. Las correcciones posteriores salen en
   una publicación nueva.
4. **Dejar rastro.** Registrar en el roadmap la decisión y en el changelog de la release
   el trabajo que efectivamente entra. Conservar los IDs y los informes de los hitos
   locales con sus SHA originales. Un número provisional puede salir de la tabla si
   pertenece a un plan sin implementación, tag ni publicación y se conserva la entrada
   histórica. Se puede asignar de nuevo al planificar otra entrega.

## Al publicar una versión

Forma parte del flujo de release, antes del commit `chore: release`:

1. En la tabla, la fila pasa a `Publicada vX.Y.Z`.
2. La sección «Última entrega publicada» se reemplaza por la de la versión nueva.
3. Se actualiza la tabla de cabecera (última revisión y próxima entrega) y se revisan las dos
   entregas siguientes: ¿siguen siendo las correctas y en ese orden? Si algo cambia, se
   registra. David confirma la próxima versión.
4. `TASKS.md` cierra la cola de la versión (archivada en `ARCHIVES.md`) y apunta a preparar
   el plan de la siguiente.

## Comprobación automática

`dcl doc-check` (regla R1) falla si la tabla repite o salta una versión, usa un estado
distinto de los dos permitidos, o si una entrega *Publicada* aparece después de una
*Planificada*.
