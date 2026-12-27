# Contributing

## Setup

You need Java 25 and Docker. The Maven wrapper is included. Start the database with `docker compose up -d`.

## How to work

- One change, one commit. The commit message is a single line in English, for example `feat(catalog): add product search`.
- Run the quick gate before you commit: `sh scripts/check.sh`. It runs the unit tests offline.
- Run `sh scripts/check.sh verify` before you open a pull request. It checks formatting (Spotless) and runs the
  integration tests, which need Docker.
- Code is organized by feature under `com.dcardenasl.apireference`; the layer rules are checked by ArchUnit
  (see [docs/adr](docs/adr)).
- Write tests with the change. Public behavior must follow the API defined in `api-reference-spec`.
- Update `CHANGELOG.md` for user-visible changes.

## Pull requests

Describe what changed and why, and say which checks you ran.
