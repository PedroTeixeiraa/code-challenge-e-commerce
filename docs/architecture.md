# Architecture

[Back to README](../README.md) · [Decision records](decisions/README.md) · [Business rules](business-rules.md)

## Runtime

```mermaid
flowchart LR
    Browser[React in the browser] -->|HTTP| Nginx[Nginx frontend container]
    Nginx -->|/api /v3/api-docs /swagger-ui| Backend[Spring Boot container]
    Backend -->|JPA and Flyway| DB[(PostgreSQL container)]
    DB --- Volume[Named database volume]
```

The frontend image builds React with Vite and serves static assets with Nginx. Nginx proxies API and Swagger routes to the backend. Only the frontend port is published by default. The database health check gates backend startup; Compose does not expose an end-to-end application readiness check for the UI.

The application is a single deployable backend. Its scheduled import work is an in-process executor, not a separate service or durable message broker.

## Feature ownership

```text
backend/src/main/java/com/example/ecommerce/
  product/
    api/             HTTP DTOs/controllers, ProductCatalog, shared product text constraint
    application/     Product CRUD and catalog use cases
    domain/          Product rules
    infrastructure/  JPA entity, repository and persistence adapter
  imports/
    api/             Multipart submission and status endpoints
    application/     Job orchestration and catalog SKU validation
    domain/          CSV input port, records, coordinator, rules and parsers
    infrastructure/  CSV reader, Spring rule configuration, worker, startup cleanup and JPA
  order/
    api/             Checkout request, order response and feature errors
    application/     Transactional checkout
    domain/          Cart policy
    infrastructure/  Orders/items/idempotency JPA mappings and adapters
```

Spring Modulith's module test verifies allowed dependencies. `imports` and `order` access the exported `product::api` boundary. `ProductCatalog` exposes catalog operations needed for imports and checkout; the imports module also reuses the exported plain-text policy. Consumers do not access another feature's entities or repositories.

HTTP controllers delegate use cases. Application services coordinate domain rules and persistence. Adapters map entities to feature DTOs, keeping JPA entities out of HTTP responses. The root `GlobalExceptionHandler` translates known feature exceptions into HTTP envelopes; it is not a separate common business module.

## Persistence and schema

| Responsibility | Owner |
| --- | --- |
| Tables, indexes and constraints | Flyway migrations V1–V3 |
| Mapping verification | Hibernate with `ddl-auto=validate` |
| CRUD and ordinary queries | Feature-local Spring Data JPA repositories |
| Business transaction boundary | Application use case, with joining adapter/catalog transactions |
| Atomic insert-if-absent for checkout key | One bound native query through `EntityManager` in a custom repository fragment |

`spring.jpa.open-in-view=false` prevents relying on an open persistence context during response rendering. PostgreSQL retains unique/check/foreign-key constraints even when a prevalidation lookup passes. Hibernate never creates or updates the schema at startup.

The persistence model consists of `products`, `import_jobs`, `orders`, `order_items` and `checkout_requests`. Order items use a composite `(order_id, product_id)` key and store purchase snapshots; the database does not require an item to read current product attributes. The Flyway history is operational schema metadata, not resettable business data.

## CSV pipeline

```mermaid
flowchart TD
    Upload[Multipart file] --> Job[Persist QUEUED job and upload]
    Job --> Worker[Bounded single worker]
    Worker --> Reader[CsvReader: UTF-8 and CSV parsing]
    Reader --> Structure[Header, column count and record limit]
    Structure --> Rules[Ordered CsvRowRule implementations]
    Rules --> Catalog[ExistingSkuValidator via ProductCatalog]
    Catalog --> Valid{Any errors?}
    Valid -->|Yes| Reject[REJECTED with line and field errors]
    Valid -->|No| Tx[One transaction: products + SUCCEEDED]
```

`CsvInput` is a small domain-owned port for a closeable record cursor. `CsvReader` implements it with Apache Commons CSV and strict UTF-8 decoding, preserving quoted/multiline records and physical starting line numbers. Parsing resources are closed after validation.

`CsvValidator` coordinates structural checks and row-rule execution. `NameValidator`, `SkuValidator` and `CategoryValidator` use Jakarta Bean Validation for required/length rules; focused price, weight and stock parsers enforce numeric syntax and precision. Their rules and final row mapping reuse the same parser logic. `DuplicateSkuValidator` uses a context created per `validate` call; singleton beans hold no per-file mutable state. `PlainTextRule` reuses the product policy.

`CsvValidationConfiguration` registers ordered row-rule beans and injects their list. Rules are plain Java classes with constructor dependencies, rather than Spring components embedded in the domain. Adding a row rule requires its implementation and bean registration, without editing the coordinator's rule loop. Structural and catalog checks have their own contracts because they operate at different stages.

`ExistingSkuValidator` performs bounded catalog lookups in the application layer. The service merges errors in stable physical-line order. Invalid candidates are never mapped into persisted products.

`ImportService` uses `TransactionTemplate` for the product-insertion/job-completion unit because processing runs through an executor callback and a private method. A self-invoked `@Transactional` method would bypass Spring's transaction proxy. The adapters and `ProductCatalog` join the JPA transaction. Failures roll back the batch; failure status is then recorded outside that rolled-back unit.

Startup cleanup marks unfinished jobs interrupted. Successful/failed/invalid outcomes clear uploaded bytes. Queues and execution ownership are not coordinated across backend replicas; see [ADR-0003](decisions/0003-atomic-imports.md).

## Checkout and concurrency

1. Validate a cart of distinct product entries and sort it by UUID string.
2. Hash its canonical product/quantity/price representation.
3. Reserve the client key with `INSERT ... ON CONFLICT DO NOTHING`, using bound parameters.
4. If another successful reservation owns the key, replay its order or reject a mismatched fingerprint.
5. Acquire `PESSIMISTIC_WRITE` product locks in deterministic order, then validate availability, quantities and current prices.
6. Compute the total using `BigDecimal`, save the order and item snapshots, link the key to the order and decrement stock.
7. Commit the application transaction. Any failure rolls back its new reservation, order and stock changes together.

The same-key conflict-safe insert lets PostgreSQL serialize competing attempts without a unique-constraint exception poisoning the losing transaction. The order header is flushed before linking the reservation, satisfying the foreign key. Product stock changes participate in JPA versioning; explicit conditional version updates detect stale administration edits.

The fingerprint normalizes decimal representation and item order. Idempotency is persisted in the same local database, not in an in-memory cache. Inventory is not reserved while a customer browses or keeps a cart open.

## Security boundaries

The product API exports `@PlainText` and its validator. HTTP field validation, direct CRUD services and CSV validation enforce the same policy. jsoup parses original and entity-decoded text locally; text-node checks and a lossless decoded-text comparison reject both actual elements and markup discarded by parsing, such as incomplete or unmatched tags. Parser error-message text and error-count limits are not used as security decisions.

This policy is complemented by bound database queries and React text rendering. The application does not execute product text as SQL, templates, URLs or HTML. Nginx's storefront headers provide an additional browser boundary, with separate Swagger routes.

There is no login or role enforcement. These safeguards address input and consistency risks in the implemented local workflow; they do not provide a complete production security model.

## Verification and evolution

The backend suite covers module boundaries, schema mismatch detection, JPA mappings, validation, API behavior, checkout races and idempotency. Frontend unit tests cover cart transformations and exact cents arithmetic. There are no claimed load-test results or full browser end-to-end coverage.

Add durable worker ownership before running multiple backend instances; add access control before public exposure; measure catalog search before adding an index/search service; and model payment state/reconciliation before integrating a real provider. The [decision records](decisions/README.md) explain these triggers individually.
