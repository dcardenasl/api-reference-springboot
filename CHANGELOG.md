# Changelog

All notable changes to this project are documented here.
Format based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), versioning follows [SemVer](https://semver.org/).

## [Unreleased]

## [0.2.0] - 2026-12-27

### Added

- Production Docker image (`Dockerfile`): Java 25 runtime running the packaged jar as a non-root user on port 8080.

### Changed

- Product and category `description` and product `sku` are validated and stored as sent, with no stripping, so a
  `sku` with surrounding spaces is 422 `invalid_format`. Names stay trimmed.
- `q` is limited to 200 code points, not UTF-16 units: 200 is accepted and 201 is 422 `too_long`.

## [0.1.0] - 2026-12-26

### Added

- REST API from api-reference-spec: JWT login with refresh rotation, users and own profile, categories, products,
  asynchronous CSV export and audit log, on PostgreSQL. It passes the conformance suite.
- Category and product names are trimmed before they are validated and stored, as the contract requires.
- Quality workflow on pull requests to `main` runs the full gate (`scripts/check.sh verify`). Release workflow on `v*`
  tags creates the GitHub Release with the notes of this changelog.
- README, MIT license, security policy, contributing guide and architecture decision records.

### Fixed

- The last active admin cannot be demoted, deactivated or deleted: the admin rows are locked and a
  concurrent mutual demotion answers 409 to one of the two.
- The CSV export prefixes a single quote to sku, name and description values that start with `=`, `+`, `-`, `@`, tab
  or CR, so a spreadsheet does not run them as formulas.
- Text with U+0000 in a request body or a query parameter answers 422 `invalid_format` instead of a 500 or a
  false 409.
