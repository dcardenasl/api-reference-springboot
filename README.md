# api-reference-springboot

A Spring Boot implementation of the API defined in [api-reference-spec](https://github.com/dcardenasl/api-reference-spec): JWT authentication
with rotating refresh tokens, users and roles, an audit log, a product catalog with categories, and an asynchronous
CSV export of products.

## Requirements

- Java 25 (the Maven wrapper `./mvnw` is included; you do not need to install Maven).
- Docker, for the local PostgreSQL database (`compose.yaml`) and for the integration tests.

## Run it

`compose.yaml` starts PostgreSQL 19 only; the application itself runs from Maven.

```sh
docker compose up -d
JWT_SECRET='replace-with-at-least-32-characters' \
ADMIN_EMAIL=admin@example.com ADMIN_PASSWORD='choose-a-password' \
./mvnw spring-boot:run
```

The API is served under `/api/v1` (for example `GET /api/v1/health`) on port 8080.

### Environment variables

| Variable | Default | Meaning |
|---|---|---|
| `DATABASE_URL` | local database from `compose.yaml` | JDBC URL; credentials go as URL parameters |
| `JWT_SECRET` | none | HS256 signing secret; at least 32 characters, otherwise the application does not start |
| `ACCESS_TOKEN_TTL_SECONDS` | `900` | Lifetime of access tokens |
| `REFRESH_TOKEN_TTL_SECONDS` | `604800` | Lifetime of refresh tokens |
| `ADMIN_EMAIL` | empty | Email of the initial admin, created at startup only if no user exists |
| `ADMIN_PASSWORD` | empty | Password of the initial admin |

## Production image

The `Dockerfile` builds the jar in a JDK stage and runs it on a Java 25 JRE-only runtime as a non-root user. It listens on
port 8080 and reads the variables of the table above.

```sh
docker build -t api-reference .
docker run --rm -p 8080:8080 \
  -e DATABASE_URL='jdbc:postgresql://host:5432/apireference?user=apireference&password=...' \
  -e JWT_SECRET='replace-with-at-least-32-characters' \
  -e ADMIN_EMAIL=admin@example.com -e ADMIN_PASSWORD='choose-a-password' \
  api-reference
```

`DATABASE_URL` and `JWT_SECRET` are required in production; no secret is baked into the image.
`sh scripts/check-image.sh` checks the image definition and `sh scripts/image-smoke.sh` builds it, runs it against
PostgreSQL 19 and checks health and the admin login (needs Docker).

## Check the code

```sh
sh scripts/check.sh          # unit tests, offline, no Docker needed
sh scripts/check.sh verify   # format check plus integration tests (needs Docker)
```

## Conformance suite

The suite lives in the [`api-reference-spec`](https://github.com/dcardenasl/api-reference-spec) repository, expected next to this one. With the application running:

```sh
sh ../api-reference-spec/conformance/run.sh http://localhost:8080
```

See [that repository's conformance README](https://github.com/dcardenasl/api-reference-spec/tree/main/conformance) for its requirements.

## Documentation

- Architecture decisions: [docs/adr](docs/adr)
- Changes: [CHANGELOG.md](CHANGELOG.md)
- Contributing: [CONTRIBUTING.md](CONTRIBUTING.md) · Security: [SECURITY.md](SECURITY.md)

## License

[MIT](LICENSE)
