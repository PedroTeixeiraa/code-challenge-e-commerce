# Architecture decision records

[Back to README](../../README.md) · [Architecture](../architecture.md)

These records describe accepted choices in the implemented challenge. They distinguish the current scope from triggers for future work. The short decision table remains in the root README so the challenge's required rationale is visible without following every link.

| Record | Decision |
| --- | --- |
| [ADR-0001](0001-modular-monolith.md) | A feature-oriented modular monolith verified with Spring Modulith |
| [ADR-0002](0002-postgresql-jpa-flyway.md) | PostgreSQL, Spring Data JPA and Flyway schema ownership |
| [ADR-0003](0003-atomic-imports.md) | Asynchronous create-only imports with atomic publication |
| [ADR-0004](0004-validation-and-text-safety.md) | Focused validation rules and shared plain-text content policy |
| [ADR-0005](0005-checkout-consistency.md) | Transactional inventory and persistent checkout idempotency |
| [ADR-0006](0006-product-search.md) | Paginated substring search without a dedicated search service |
| [ADR-0007](0007-money-and-payments.md) | USD assumption, decimal money and simulated payments |

Every record provides context, the decision, alternatives, consequences and an explicit reason to revisit it. Status “Accepted” describes the current implementation rather than a promise of production completeness.
