# ADR-0006: Paginated substring product search

**Status:** Accepted

## Context

The challenge requires finding products, with no specified relevance ranking, catalog scale or search-service infrastructure.

## Decision

Search active product name, SKU and category with case-insensitive substring matching in PostgreSQL. Bind the search value, escape wildcard characters, order by lowercase name and UUID, and expose bounded page size with a count. Keep search in the product module.

## Alternatives

- **Exact/prefix-only search:** cheaper for some queries but less useful when the customer remembers part of a product name.
- **PostgreSQL full-text/trigram indexing:** a reasonable next step after choosing desired language, matching and ranking behavior.
- **Dedicated search engine:** adds richer relevance and independent scale, plus another service and synchronization/index-rebuild work.

## Consequences

Local setup stays small and user text cannot become a SQL query fragment. Leading-wildcard matching and counts can become expensive as the catalog grows; no search throughput guarantee is claimed. Search is not fuzzy or accent-insensitive, and description is not included. UUID tie-breaking gives deterministic ordering for equal names, but offset pages are not a snapshot during concurrent changes.

## Revisit when

Measured latency, catalog size or requirements for typo tolerance/ranking justify indexes or a dedicated search service. Use production-like query plans and data sizes before choosing the extension.
