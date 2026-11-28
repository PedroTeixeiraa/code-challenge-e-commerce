# ADR-0001: Feature-oriented modular monolith

**Status:** Accepted

## Context

Products, imports and checkout belong to one local application. Imports and checkout both need product behavior and atomic access to inventory/catalog writes. The challenge requires a runnable UI and container deployment, with enough clarity for another engineer to extend it.

## Decision

Use one Spring Boot application with `product`, `imports` and `order` modules. Each feature owns API/application/domain/infrastructure packages. Export product integration operations through `product::api` and verify dependencies with Spring Modulith tests. Keep the exception advice and application bootstrap at the root.

## Alternatives

- **Microservices:** separate deployment and ownership, but introduce network failures, distributed transactions, service discovery and more local setup.
- **Global controller/service/repository folders:** initially familiar, but scatter each feature and make cross-feature ownership less visible.

## Consequences

One deployment and database keep consistency and local operations straightforward. Module checks prevent some accidental coupling; they do not isolate runtime failures or resources. A deployment changes the whole backend. The feature boundaries require discipline even within a single process.

## Revisit when

Teams need independent release cycles or measured workloads justify separate scaling. Extract a capability only after defining event/API contracts, data ownership and failure/reconciliation behavior.
