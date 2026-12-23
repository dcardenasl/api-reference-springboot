# Changelog

All notable changes to this project are documented here.
Format based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), versioning follows [SemVer](https://semver.org/).

## [Unreleased]

### Fixed

- The last active admin cannot be demoted, deactivated or deleted: the admin rows are locked and a
  concurrent mutual demotion answers 409 to one of the two.
- The CSV export prefixes a single quote to sku, name and description values that start with `=`, `+`, `-`, `@`, tab
  or CR, so a spreadsheet does not run them as formulas.
- Text with U+0000 in a request body or a query parameter answers 422 `invalid_format` instead of a 500 or a
  false 409.

### Added

- REST API from api-reference-spec: JWT login with refresh rotation, users and own profile, categories, products,
  asynchronous CSV export and audit log, on PostgreSQL. It passes the conformance suite.
- README, MIT license, security policy, contributing guide and architecture decision records.
