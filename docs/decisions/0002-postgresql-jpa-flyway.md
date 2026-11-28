# ADR-0002: PostgreSQL with JPA and Flyway

**Status:** Accepted

## Context

SKU uniqueness, nonnegative inventory, order snapshots and checkout retries need reliable relational constraints and transactions. Schema evolution must be reproducible when a reviewer starts a fresh database.

## Decision

Use PostgreSQL 16 with feature-owned Spring Data JPA entities, repositories and adapters. Flyway migrations create/change the schema; Hibernate uses `ddl-auto=validate`. Disable Open Session in View. Keep one narrowly scoped, bound native insert for PostgreSQL conflict-safe idempotency reservation.

## Alternatives

- **Document database:** useful for different aggregate/query needs, but provides no clear advantage for this relational workflow.
- **Direct SQL repositories:** explicit SQL control, but more manual mapping and persistence plumbing; JPA was selected for the whole persistence model.
- **Hibernate schema auto-update:** convenient for prototypes, but makes reviewed schema history and reproducible upgrades less explicit.

## Consequences

Database constraints remain authoritative after prechecks and under concurrency. JPA reduces mapping boilerplate but requires awareness of flush ordering, bulk updates and persistence contexts. The native insert deliberately depends on PostgreSQL; database portability is not a goal of the current challenge. Queries still require bound input even when using an ORM.

## Revisit when

Profiling identifies queries requiring specialized SQL, batching or a different data model. Keep those choices inside feature persistence adapters, and evolve the schema through new migrations rather than ORM DDL.
