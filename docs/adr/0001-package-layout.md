# 0001. Package layout by feature

Status: Accepted

## Context

The code should read as it is on GitHub, and its architecture should be verified rather than promised.

## Decision

The root package is `com.dcardenasl.apireference`, split by feature: `health`, `auth`, `user`, `category`, `product`,
`audit`, `export` and `common`. Each feature holds its controller, service, repository, entity and DTOs. DTOs are
Java records, mapping is manual, and dependencies are injected through constructors (no Lombok, no MapStruct).

Controllers do not access repositories. A feature uses another feature through its service and the types that service
exposes, never through its repository or its controller. An ArchUnit test enforces both rules: it rejects any
dependency on a `Repository` or a `Controller` of another feature.

## Consequences

A feature can be read in one directory. Cross-feature coupling fails the build instead of drifting.
