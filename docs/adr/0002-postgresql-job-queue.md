# 0002. PostgreSQL job queue

Status: Accepted

## Context

The product export runs asynchronously: the request returns 202 and the CSV is produced later. A job must survive an
application restart, and adding a message broker would add infrastructure for a single use.

## Decision

Jobs are rows in a `jobs` table in PostgreSQL. A `@Scheduled` worker in the same application claims pending jobs one
at a time with `SELECT ... FOR UPDATE SKIP LOCKED`, writes the CSV into `jobs.result` and updates the status.
At the start of each run the worker marks as failed the jobs that have been running too long, which a crashed worker
leaves behind.

## Consequences

No extra service to run, and several instances can claim different jobs without conflicts. Throughput is limited by
the database and the polling interval, and CSV results are stored in the database. A dedicated broker can replace
this if the load grows.
