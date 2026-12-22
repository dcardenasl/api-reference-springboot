# Reglas de commit

**Todo commit se hace con el skill `commit-flow`, sin excepción, con cualquier modelo, proveedor o herramienta.** Ese skill aplica estas reglas. Además, el hook `commit-msg` hace cumplir el formato del mensaje, pero no reemplaza el skill: un commit sin el skill es un incumplimiento aunque el mensaje sea válido.

```bash
git commit -m "type(scope): subject in english"
```

**Una sola línea. Un solo `-m`. En inglés. Imperativo. Minúscula después de los dos puntos.
Sin punto final.** Tipos permitidos: `feat fix docs chore refactor test perf style ci build`.

Antes de escribir un mensaje, mirar `git log --oneline | head -15` y calcar el estilo real del
repo. Si el historial del repo muestra otra convención, manda la del repo.

| Prohibido | Por qué |
|---|---|
| Cuerpo del mensaje o texto tras la primera línea | Una línea, siempre; el detalle vive en el CHANGELOG |
| Cualquier trailer (`Co-Authored-By` incluido) | Sin atribución de ningún tipo |
| Mencionar Claude, AI o Anthropic, en el commit, el PR o el tag | El repo lo prohíbe |
| Mensajes en español | El historial va en inglés |
| `--no-verify` | Los hooks detectan problemas reales; se arreglan, no se saltan |
| `--amend` después de que falle un hook | Se crea un commit nuevo |
| `git add .` o `git add -A` | Se nombran los archivos uno por uno |
| Asuntos vagos (`fix bug`, `update code`) | Qué cambió y dónde |

Nunca, sin confirmación explícita de David: `git push` (cualquier push a remoto, incluido `--force`), `git reset --hard`, `git clean -fd`,
`git checkout -- .`.

Si un hook falla: mostrar el error, arreglar la causa y crear un commit nuevo. Nunca revertir
con comandos destructivos.

**Una tarea, un commit de integración en `dev`.** El integrador marca `[x]` en `TASKS.md` dentro de ese commit (ADR 0018, ADR 0019).

**Id de tarea en el asunto (ADR 0003).** El asunto de un commit que añade `[x]` termina en uno o más bloques
` [ID]` con el id de cada tarea que marca: `feat(kit): require the task id in commits that close a task [PP-17]`.
Varios ids van pegados o separados por un espacio (`[PP-17][PP-18]` o `[PP-17] [PP-18]`). Un commit puede citar
tareas que no cierra, y una tarea puede tener varios commits. Reglas de `tarea-check`:

- Cada `[x]` nuevo exige su id en el asunto; cada id citado debe existir en `TASKS.md` o en `docs/tareas/`.
- El id se compara entero (`[PP-1]` no vale por `PP-17`) y no se repite en el asunto.
- Un id no puede contener una palabra que el hook de mensajes bloquea (por ejemplo `ai`): se elige otro prefijo.
- Un commit sin `[x]` ni id no necesita nada. El histórico no se revisa. Con `--amend` se evalúa contra `HEAD~1`.
- Sin trailers ni cuerpo: el id va solo en el asunto.

`python3 .dcl/dcl.py tarea-check --mensaje <archivo>` lo comprueba; lo llama el hook `commit-msg` solo si existe
`.dcl/dcl.py`. Si la comprobación no puede ejecutarse (falta `python3`, `TASKS.md` o git) el commit no se bloquea y el
hook escribe un aviso en la salida de error: ese commit no fue comprobado. Una violación sí bloquea.

**Historial e integración.** Una rama `tarea/<ID>` es temporal: admite los commits que necesite y trae `dev`
con merge. Al completarse, entra a `dev` como **un solo commit** que cita cada tarea cuyo `[x]` entra con él, y
la rama y su worktree se borran; al terminar solo quedan `dev` y `main`. En `dev` no hay rebase, `--amend` de
commits ya registrados ni `git pull --rebase`. El procedimiento está en `commit-flow`.

**CHANGELOG:** solo para cambios que un usuario nota (`feat`, `fix`, `perf`). Se agrega bajo la
versión no publicada que ya exista; nunca se inventa un número de versión nuevo. Formato del
bullet: `- **NombreOEndpoint**: qué cambió y por qué importa. Una frase, concreta.`
