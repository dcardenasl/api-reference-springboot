# Copia del contrato de api-reference-spec

Copia de solo lectura del repo `api-reference-spec`, commit `aa4b1bbdf6c839b343dbae208f6b718bd32d6a3c`. No la edites aquí: un cambio de contrato se hace
en la spec y se vuelve a copiar. `openapi/` es la copia del contrato OpenAPI.

## Anexo A: contrato autoritativo de la API v1

### A.1 Convenciones transversales

- **Base:** `/api/v1`. Cuerpos JSON UTF-8 (`Content-Type: application/json`). Los errores usan
  `application/problem+json`. El único cuerpo no JSON es el CSV de exportación (`text/csv`).
- **Autenticación:** `Authorization: Bearer <access_token>` en todo salvo `GET /health`, `POST /auth/login` y
  `POST /auth/refresh`. Un 401 incluye la cabecera `WWW-Authenticate: Bearer`.
- **Identificadores:** UUID v4 en minúsculas. Un identificador de ruta que no sea un UUID válido responde **404**
  (igual que uno inexistente), nunca 400 ni 500.
- **Fechas:** RFC 3339 en UTC con sufijo `Z` (por ejemplo `2026-12-21T15:04:05Z`; los milisegundos son opcionales).
- **Cuerpos de entrada:** solo se aceptan los campos documentados. Un campo desconocido produce 422 con código
  `unknown_field`. Un JSON malformado, un cuerpo que no es un objeto o un `Content-Type` distinto de JSON produce 400.
  Un PATCH con objeto vacío `{}` produce 422 con código `required` en `field: "body"`.
- **Respuestas de un recurso:** el objeto del recurso sin envoltorio. **Listados:** ver A.3.
- **Sin idempotencia ni limitación de tasa** en v0.1 (queda en la Reserva del roadmap). El código 429 no se usa.
- **Acceso:** `user` y `admin` leen categorías, productos y sus propios jobs, y crean/editan/borran categorías y
  productos. Solo `admin` gestiona usuarios y lee la auditoría. `GET/PATCH /users/me` es para cualquier usuario.
  Sin token o con token inválido o vencido: 401. Rol insuficiente: 403.

### A.2 Errores (Problem Details, RFC 9457)

Forma obligatoria de todo error:

```json
{
  "type": "urn:api-reference:problem:validation-error",
  "title": "Validation failed",
  "status": 422,
  "detail": "One or more fields are invalid.",
  "errors": [
    { "field": "email", "code": "invalid_format", "message": "Must be a valid email address." }
  ]
}
```

- `errors` solo aparece en 422. `title`, `status` y `type` siempre. `detail` y `instance` son opcionales.
- `type` por estado: 400 `bad-request`, 401 `unauthorized`, 403 `forbidden`, 404 `not-found`, 409 `conflict`,
  422 `validation-error`; todos con prefijo `urn:api-reference:problem:`.
- Valores permitidos de `errors[].code`: `required`, `invalid_format`, `too_short`, `too_long`, `out_of_range`,
  `invalid_value`, `unknown_reference`, `unknown_field`. Las pruebas comprueban `field` y `code`, nunca `message`.
- `errors[].field` usa el nombre del campo del cuerpo o del parámetro de consulta (`email`, `price_cents`, `page`).
  Para un parámetro de consulta inválido, 422.
- Un 500 nunca debe filtrar trazas, SQL ni rutas. Si ocurre, devuelve `status: 500` con `type`
  `urn:api-reference:problem:internal-error` y sin detalles internos.
- 401 por credenciales inválidas en login: mismo cuerpo para email inexistente, contraseña incorrecta o usuario
  inactivo (no revela cuál).

### A.3 Paginación, orden y búsqueda (todos los listados)

- Parámetros: `page` (entero ≥ 1, por defecto 1), `per_page` (entero 1 a 100, por defecto 20), `sort`, `q`.
- Valores fuera de rango o no numéricos: 422 con `field` igual al parámetro y `code` `out_of_range` o `invalid_format`.
- `sort` acepta solo los valores listados por recurso. Un prefijo `-` significa descendente. Valor no permitido: 422
  con `field: "sort"`, `code: "invalid_value"`. Todo orden se desempata por `id` ascendente para ser determinista.
- `q`: búsqueda de subcadena sin distinguir mayúsculas, sobre los campos que indique cada recurso. Vacío se ignora.
- Respuesta:

```json
{
  "data": [ { "id": "..." } ],
  "meta": { "page": 1, "per_page": 20, "total": 3, "total_pages": 1 },
  "links": {
    "self": "/api/v1/products?page=1&per_page=20",
    "first": "/api/v1/products?page=1&per_page=20",
    "prev": null,
    "next": null,
    "last": "/api/v1/products?page=1&per_page=20"
  }
}
```

- `total_pages` es `ceil(total / per_page)`, y 0 cuando `total` es 0. Una página posterior a la última devuelve 200 con
  `data: []`. Los enlaces son rutas relativas que conservan los filtros y el orden; `prev` y `next` son `null` si no
  existen; con `total` 0, `last` apunta a `page=1`.

### A.4 Modelos

**User** (respuesta): `id`, `email`, `name`, `role` (`admin` | `user`), `active` (booleano), `created_at`,
`updated_at`. La contraseña nunca se devuelve ni se audita.

| Campo de entrada | Regla |
|---|---|
| `email` | requerido al crear; formato de email; máximo 254; único sin distinguir mayúsculas (si no, 409); se guarda en minúsculas |
| `name` | requerido al crear; 1 a 100 caracteres tras recortar espacios |
| `password` | requerido al crear; 12 a 128 caracteres |
| `role` | opcional; `admin` | `user`; por defecto `user` |
| `active` | opcional en PATCH; booleano |

**Category** (respuesta): `id`, `name`, `description` (string o null), `created_at`, `updated_at`.
`name` 1 a 80, único sin distinguir mayúsculas (409). `description` null o hasta 500 caracteres.

**Product** (respuesta): `id`, `sku`, `name`, `description` (string o null), `price_cents`, `category_id`, `stock`,
`active`, `created_at`, `updated_at`.

| Campo de entrada | Regla |
|---|---|
| `sku` | requerido; 3 a 40; patrón `^[A-Za-z0-9._-]+$`; único sin distinguir mayúsculas (409) |
| `name` | requerido; 1 a 120 |
| `description` | opcional; null o hasta 2000 |
| `price_cents` | requerido; entero 0 a 100000000 (no decimal ni cadena) |
| `category_id` | requerido; UUID de una categoría existente, si no 422 `unknown_reference` |
| `stock` | opcional; entero ≥ 0; por defecto 0 |
| `active` | opcional; booleano; por defecto true |

**AuditEntry** (respuesta): `id`, `occurred_at`, `actor_id` (UUID o null), `action` (`create` | `update` | `delete`),
`entity_type` (`user` | `category` | `product`), `entity_id`, `changes` (objeto con `before` y `after`).
- `create`: `before` es `null` y `after` contiene los campos del recurso creado.
- `update`: `before` y `after` contienen solo los campos que cambiaron, con el mismo conjunto de claves.
- `delete`: `before` contiene los campos del recurso borrado y `after` es `null`.
- Ningún campo `password` ni hash aparece jamás en `changes`. La entrada se escribe antes de enviar la respuesta de la
  escritura, de modo que una lectura posterior la ve. Login, logout y exportaciones no se auditan.

**Job** (respuesta): `id`, `type` (`products_export`), `status` (`pending` | `running` | `succeeded` | `failed`),
`created_at`, `started_at` (fecha o null), `finished_at` (fecha o null), `error` (string o null), `result_url`
(string o null; ruta `/api/v1/jobs/{id}/result` solo cuando `status` es `succeeded`).

**TokenPair** (respuesta de login y refresh): `access_token` (JWT), `refresh_token` (cadena opaca de al menos 32
caracteres), `token_type` siempre `Bearer`, `expires_in` (segundos de vigencia del access, entero positivo).

### A.5 Endpoints (26 operaciones, `operationId` exactos)

| Método y ruta | operationId | Acceso | Éxito | Errores posibles |
|---|---|---|---|---|
| `GET /health` | `healthCheck` | público | 200 `{"status":"ok"}` | |
| `POST /auth/login` | `login` | público | 200 TokenPair | 401, 422, 400 |
| `POST /auth/refresh` | `refreshToken` | público | 200 TokenPair | 401, 422, 400 |
| `POST /auth/logout` | `logout` | autenticado | 204 | 401, 422, 400 |
| `GET /users` | `listUsers` | admin | 200 lista | 401, 403, 422 |
| `POST /users` | `createUser` | admin | 201 + `Location` | 401, 403, 409, 422, 400 |
| `GET /users/{id}` | `getUser` | admin | 200 | 401, 403, 404 |
| `PATCH /users/{id}` | `updateUser` | admin | 200 | 401, 403, 404, 409, 422, 400 |
| `DELETE /users/{id}` | `deleteUser` | admin | 204 | 401, 403, 404, 409 |
| `GET /users/me` | `getCurrentUser` | autenticado | 200 | 401 |
| `PATCH /users/me` | `updateCurrentUser` | autenticado | 200 | 401, 422, 400 |
| `GET /categories` | `listCategories` | autenticado | 200 lista | 401, 422 |
| `POST /categories` | `createCategory` | autenticado | 201 + `Location` | 401, 409, 422, 400 |
| `GET /categories/{id}` | `getCategory` | autenticado | 200 | 401, 404 |
| `PATCH /categories/{id}` | `updateCategory` | autenticado | 200 | 401, 404, 409, 422, 400 |
| `DELETE /categories/{id}` | `deleteCategory` | autenticado | 204 | 401, 404, 409 |
| `GET /products` | `listProducts` | autenticado | 200 lista | 401, 422 |
| `POST /products` | `createProduct` | autenticado | 201 + `Location` | 401, 409, 422, 400 |
| `GET /products/{id}` | `getProduct` | autenticado | 200 | 401, 404 |
| `PATCH /products/{id}` | `updateProduct` | autenticado | 200 | 401, 404, 409, 422, 400 |
| `DELETE /products/{id}` | `deleteProduct` | autenticado | 204 | 401, 404 |
| `POST /products/exports` | `createProductExport` | autenticado | 202 Job + `Location` | 401, 422, 400 |
| `GET /jobs/{id}` | `getJob` | dueño o admin | 200 Job | 401, 404 |
| `GET /jobs/{id}/result` | `getJobResult` | dueño o admin | 200 `text/csv` | 401, 404, 409 |
| `GET /audit-entries` | `listAuditEntries` | admin | 200 lista | 401, 403, 422 |
| `GET /audit-entries/{id}` | `getAuditEntry` | admin | 200 | 401, 403, 404 |

La ruta `/users/me` se resuelve antes que `/users/{id}`. En `/users/{id}`, un valor que no sea UUID es 404.

### A.6 Reglas por endpoint

**Auth**
- `login` recibe `{email, password}` (ambos requeridos). Éxito solo si el usuario existe, está activo y la contraseña
  coincide. El email se compara sin distinguir mayúsculas.
- El access token es un JWT firmado con claims mínimos `sub` (id del usuario), `role` y `exp`. Vigencia propuesta 15
  minutos, configurable. El contrato no fija el algoritmo.
- El refresh token es opaco, de un solo uso, con vigencia propuesta de 7 días, configurable. Se guarda hasheado.
  Cada refresh devuelve un par nuevo y deja inservible el token presentado. Presentar un refresh ya usado, vencido o
  revocado devuelve 401 y, si fue un token ya usado, revoca todos los refresh de la misma cadena (familia).
- `refreshToken` recibe `{refresh_token}`. `logout` recibe `{refresh_token}`, requiere un access token válido, revoca
  la familia de ese refresh y devuelve 204. Un refresh desconocido también devuelve 204 (idempotente). El access token
  ya emitido sigue válido hasta su `exp`; el contrato no exige lista negra.
- Un usuario desactivado (`active=false`) o borrado no puede renovar: su refresh devuelve 401.

**Usuarios**
- `listUsers`: filtros `role`, `active` (`true`|`false`), `q` (sobre `email` y `name`); `sort` permitido: `email`,
  `-email`, `name`, `-name`, `created_at`, `-created_at`; por defecto `-created_at`.
- `createUser`: admin crea; `Location` es `/api/v1/users/{id}`. No existe registro público.
- `updateUser`: acepta `email`, `name`, `role`, `active`, `password`. Un admin no puede cambiar a `user`,
  desactivar ni borrar su **propia** cuenta: 409 con `type` de conflicto. Al desactivar o cambiar la contraseña de un
  usuario se revocan todos sus refresh tokens. Además, `updateUser` y `deleteUser` responden 409 antes de dejar al
  sistema sin el último administrador activo, también con peticiones concurrentes.
- `deleteUser`: borrado definitivo; revoca sus refresh tokens. Sus entradas de auditoría conservan el `actor_id`.
- `getCurrentUser` devuelve al usuario del token. `updateCurrentUser` acepta `name`, `current_password` y
  `new_password`; para cambiar contraseña se exigen ambas, y `current_password` incorrecto es 422 con
  `field: "current_password"` y `code: "invalid_value"`. No puede cambiar `role`, `email` ni `active` (campo
  desconocido: 422 `unknown_field`).

**Categorías**
- Filtros: `q` sobre `name` y `description`. `sort`: `name`, `-name`, `created_at`, `-created_at`; por defecto `name`.
- `deleteCategory`: 409 si tiene productos asociados.
- `updateCategory`: acepta `name` y `description`.

**Productos**
- Filtros: `category_id` (UUID; si es inválido, 422 `invalid_format`), `active`, `min_price_cents`,
  `max_price_cents` (enteros ≥ 0), `q` (sobre `name`, `sku` y `description`). `sort`: `name`, `-name`, `price_cents`,
  `-price_cents`, `created_at`, `-created_at`; por defecto `-created_at`.
- `updateProduct` acepta cualquier campo de entrada de Product salvo `id`, `created_at` y `updated_at`.
- `deleteProduct`: borrado definitivo.
- `updated_at` cambia en cada PATCH exitoso; `created_at` nunca cambia.

**Exportación**
- `createProductExport` recibe un objeto opcional con `category_id` y `active` (mismos formatos que los filtros).
  Responde 202 con el Job en `pending` y `Location: /api/v1/jobs/{id}`. Un cuerpo vacío o ausente equivale a `{}`.
- La exportación se procesa de forma asíncrona (cola o trabajador, a elección de la implementación). Con 1000 productos
  o menos debe llegar a `succeeded` en menos de 15 segundos. Los estados solo avanzan:
  `pending` → `running` → `succeeded` o `failed`.
- `getJob`: solo el usuario que lo creó o un admin; otro usuario recibe 404 (no revela existencia).
- `getJobResult`: 200 con `Content-Type: text/csv; charset=utf-8` y `Content-Disposition: attachment;
  filename="products-<job id>.csv"` si el job está `succeeded`; 409 si no (pendiente, en curso o fallido).
- CSV según RFC 4180: fin de línea CRLF, UTF-8 sin BOM, campos con comas, comillas o saltos de línea entre comillas
  dobles con las comillas duplicadas. En las columnas de texto, un valor que empieza por `=`, `+`, `-`, `@`, tabulador o
  CR lleva una comilla simple inicial (`'`) para que una hoja de cálculo no lo ejecute como fórmula. Primera fila, exacta:
  `id,sku,name,description,price_cents,category_id,stock,active,created_at,updated_at`. Una fila por producto que cumpla
  los filtros, ordenadas por `created_at` ascendente y luego `id`. `description` null se escribe vacío; `active` como
  `true` o `false`.

**Auditoría**
- `listAuditEntries`: filtros `entity_type`, `entity_id`, `actor_id`, `action`, `from` y `to` (fechas RFC 3339,
  inclusivas, sobre `occurred_at`). `sort`: `occurred_at`, `-occurred_at`; por defecto `-occurred_at`.
- Solo lectura: no existen rutas de escritura sobre la auditoría.

### A.7 Configuración que cada implementación debe aceptar (variables de entorno)

`DATABASE_URL`, `JWT_SECRET` (mínimo 32 caracteres), `ACCESS_TOKEN_TTL_SECONDS` (por defecto 900),
`REFRESH_TOKEN_TTL_SECONDS` (por defecto 604800), `ADMIN_EMAIL` y `ADMIN_PASSWORD`. Al arrancar, si no existe ningún
usuario, se crea un admin con `ADMIN_EMAIL` y `ADMIN_PASSWORD` (idempotente; nunca sobrescribe). Esto es contrato
operativo para las referencias, no un endpoint.
