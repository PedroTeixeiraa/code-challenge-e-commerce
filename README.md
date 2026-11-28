# Code Challenge: E-commerce

A local e-commerce application with a React storefront, product administration, asynchronous CSV imports and simulated checkout. Run the frontend, Spring Boot backend and PostgreSQL together with Docker Compose.

The implementation emphasizes predictable behavior when data is invalid, prices change, requests are retried or buyers compete for the last item. Database constraints, transactions, product versions and idempotency protect those flows.

## Start here

```sh
docker compose up --build -d
```

Open **[http://localhost:8080](http://localhost:8080)**. The first build downloads images and dependencies and can take several minutes. The database health check gates backend startup; if the UI opens before the backend is ready, check `docker compose logs backend` and refresh once startup completes.

**Prerequisites:** Docker Engine or Docker Desktop running, with Docker Compose v2. Java, Maven and Node.js are needed only for running checks outside the containers.

The catalog starts empty on a new database. There is no automatic seed. Import [examples/products-valid.csv](examples/products-valid.csv) for three ready-to-purchase products, or create one through **Manage products**.

| Entry point | Purpose |
| --- | --- |
| [Storefront](http://localhost:8080) | Browse, search and purchase products |
| [Swagger UI](http://localhost:8080/swagger-ui.html) | Explore and call the API |
| [OpenAPI JSON](http://localhost:8080/v3/api-docs) | Generated API contract |
| [Manual evaluation guide](docs/manual-testing.md) | Repeatable success and failure scenarios |

If port 8080 is occupied, set an alternative before starting:

```sh
export ECOMMERCE_PORT=8090
docker compose up --build -d
```

Use `http://localhost:8090` for the UI and API documentation in that case. Run Compose commands from the repository root. PostgreSQL and the backend have no published host ports in the default configuration; Nginx proxies the API on the frontend port.

## Review the application

1. Open **Manage products → + Add product**. Create `Review Notebook`, SKU `REVIEW-NOTEBOOK`, price `12.50`, stock `5`. Save, edit its description, then find it by searching `notebook`.
2. Open **Import**, select [products-valid.csv](examples/products-valid.csv) and submit. Expect **Import complete** with three products added. Submitting it again should reject the batch because the SKUs are already reserved.
3. Open **Shop**, clear any search filter, add a product to the cart and place an order. Expect confirmation, an order UUID and an approved simulated payment. Inventory decreases by the purchased quantity.
4. Open **Manage products**, remove a product and confirm it disappears from search. Its SKU remains reserved.
5. Import the original [loanpro-products.csv](examples/loanpro-products.csv). Expect validation errors and no products from that batch. This is the intended result for the supplied data.

Use the [manual testing guide](docs/manual-testing.md) to evaluate price changes, stale edits, insufficient stock, unsafe markup and checkout retries. It also explains how to clear the database and browser-local cart independently.

## Challenge requirements

| Requirement | Implementation | Where to evaluate |
| --- | --- | --- |
| Local SQL/NoSQL database | PostgreSQL 16, persisted in a Compose named volume | `compose.yaml`, restart the application |
| Product CRUD | Create, read, update and logical deletion with optimistic version checks | **Manage products**, `/api/products` |
| CSV product import | Create-only asynchronous jobs with row errors and atomic writes | **Import**, `/api/imports` |
| Supplied CSV and download date | Original sample retained unchanged; downloaded **November 25, 2026** | [Original CSV](examples/loanpro-products.csv) |
| Product search | Paginated, case-insensitive search over name, SKU and category | **Shop**, **Manage products** |
| Purchase with fake payment | Server-side price/stock validation, transactional checkout, persisted idempotency | **Cart**, `/api/orders` |
| UI for management, search and purchase | React application with all three workflows | [Storefront](http://localhost:8080) |
| Runnable in Docker | Multi-stage frontend/backend builds and Compose orchestration | `docker compose up --build -d` |
| Decisions, approach and alternatives | Summary below and individual decision records | [Decision index](docs/decisions/README.md) |
| Local run instructions | Startup, ports, logs, checks and reset procedure | This README and [manual testing](docs/manual-testing.md) |
| AI usage and code comments | AI assisted development; explanations are in documentation, with source code comments removed | Source and decision records |

The required CSV columns are `name`, `sku`, `description`, `category`, `price`, `stock` and `weight_kg`. JSON requests use `weightKg`; see [business rules](docs/business-rules.md) for their exact types and constraints.

## Architecture and approach

```mermaid
flowchart LR
    User[Browser / React] --> Web[Nginx]
    Web -->|REST and API docs| App[Spring Boot / Spring Modulith]
    App --> Product[Product module]
    App --> Import[Import module + worker]
    App --> Order[Order module]
    Import -->|ProductCatalog| Product
    Order -->|ProductCatalog| Product
    Product --> DB[(PostgreSQL)]
    Import --> DB
    Order --> DB
```

The backend is a **modular monolith** with `product`, `imports` and `order` features. Each feature owns its API, application services, domain rules and persistence. Spring Modulith checks the module boundaries. Feature-local Spring Data JPA repositories handle persistence; Flyway owns schema changes and Hibernate only validates mappings.

CSV parsing, structural validation, individual field rules and catalog checks have separate responsibilities. Spring composes the row validators; each file gets its own duplicate-tracking context. Validation completes before product writes. Successful batch insertion and import completion commit together.

Checkout locks products in a deterministic order and commits order snapshots, the idempotency result and inventory changes in one transaction. Product edits carry a version to detect stale writes. Money uses decimal arithmetic on the server and integer cents for frontend calculations.

### Decisions and alternatives

| Decision | Why this approach | Alternative and when to reconsider |
| --- | --- | --- |
| Modular monolith with Spring Modulith | Clear ownership with one deployment and local transactions | Microservices when independent ownership/deployment justifies distributed consistency and operations |
| PostgreSQL + Spring Data JPA + Flyway | Relational constraints, transaction/locking support, mapped persistence and explicit schema history | NoSQL for a different data model; direct SQL for measured query needs |
| Asynchronous, atomic imports | UI can poll progress; any invalid row prevents partial catalog changes | Durable queue/staging for multiple instances, automatic recovery or much larger files |
| Small validation classes + Bean Validation + jsoup | Rules can be changed/tested independently; a shared plain-text policy covers CSV and direct writes | Rich HTML sanitization if formatted descriptions become a product requirement |
| Persistent idempotency and inventory locks | A successful retry returns the same order; competing buyers cannot both consume the last unit | Distributed inventory/payment workflows if those responsibilities become separate services |
| Substring search and USD decimal prices | Meet the brief without another service or an unspecified currency model | Search indexing after measuring catalog/query needs; multi-currency with explicit rounding and currency contracts |

Read the [architecture guide](docs/architecture.md) and [decision records](docs/decisions/README.md) for the consequences and boundaries of these choices.

## Rules that affect evaluation

- **SKU identity:** unique, case-sensitive, trimmed, immutable after creation and reserved even after deletion.
- **Safe product text:** name, SKU, description and category accept plain text. HTML elements, comments and incomplete markup are rejected, including markup revealed by one HTML-entity decoding pass. Values are rejected with errors, not silently stripped.
- **SQL injection protection:** all database query values are bound parameters. SQL-looking text and apostrophes remain literal data; keyword blacklists are not used. React renders values as text rather than inserting raw HTML.
- **Atomic imports:** any validation error rejects the whole file. Imports create new products and do not overwrite existing records. Maximum upload: 5,000,000 bytes; maximum nonempty data records: 10,000.
- **Checkout authority:** the backend computes totals and validates current prices and inventory. A price change requires cart review; stock conflicts create no partial order.
- **Retries:** reuse the UUID `Idempotency-Key` for the same cart. A successful replay returns the stored order. A different cart with an already-used key returns a conflict.

[Business rules](docs/business-rules.md) include numeric limits, import statuses, pagination and concurrency details. [Use cases](docs/use-cases.md) include executable HTTP examples and error shapes.

## Example CSV files

**The supplied example was downloaded on November 25, 2026.** It is preserved unchanged as [examples/loanpro-products.csv](examples/loanpro-products.csv). It contains invalid prices, negative stock, duplicate SKUs and markup, so rejecting it is expected. Correct a copy if you want to explore individual errors; keep the original as a reproducible negative case.

For a successful first import, use [examples/products-valid.csv](examples/products-valid.csv). It is a separate project-authored fixture, not a replacement for the supplied download.

```csv
name,sku,description,category,price,stock,weight_kg
Everyday Notebook,DEMO-NOTEBOOK,Plain paper notebook,Stationery,12.50,10,0.2500
```

## API overview

| Method and route | Behavior | Main outcomes |
| --- | --- | --- |
| `GET /api/products?query=&page=0&size=20` | Search active products | `200`; invalid pagination `400` |
| `GET /api/products/{id}` | Read an active product | `200`, `404` |
| `POST /api/products` | Create | `201`; validation `400`; reserved SKU `409` |
| `PUT /api/products/{id}` | Update with current `version` | `200`, `400`, `404`; stale version/SKU change `409` |
| `DELETE /api/products/{id}` | Logical deletion | `204`, `404` |
| `POST /api/imports` | Submit multipart field `file` | `202` with job; empty/oversized application-level upload `400` |
| `GET /api/imports/{id}` | Read status and row errors | `200`, `404` |
| `POST /api/orders` | Checkout with UUID `Idempotency-Key` | `200` for creation/replay; invalid cart `400`; conflict `409` |

A `202` import response means the job was accepted, not that validation succeeded. Poll the job until a terminal state. Oversized requests rejected by the Nginx or multipart transport layer can have a different response from the controller's file-size validation. See [use cases](docs/use-cases.md) and the live Swagger UI for details.

## Checks and build

### Backend

Requires Java 21 and Maven. Integration tests require Docker and use disposable PostgreSQL Testcontainers databases, separate from the Compose application database. Integration classes configured with `disabledWithoutDocker` are skipped if Docker is unavailable; a green run without Docker is not full database verification.

```sh
cd backend
mvn verify
mvn spotless:check
```

Format modified Java sources with `mvn spotless:apply`. Run module boundary verification independently with `mvn -Dtest=ModularityTests test`.

### Frontend

Requires Node.js 20+ and npm.

```sh
cd frontend
npm ci
npm test
npm run build
```

Backend checks cover schema validation, repositories, product rules, CSV structure and security, atomic import outcomes, stale writes, concurrency and checkout idempotency. Frontend tests cover cart transformations and money handling; they are not browser end-to-end tests. Docker image builds skip backend tests, so image creation alone does not replace these checks.

## Operations and limitations

```sh
docker compose ps
docker compose logs -f backend
docker compose down
```

`down` stops/removes service containers but retains the named database volume. See [safe local reset instructions](docs/manual-testing.md#reset-local-data) before deleting data. Existing browser cart contents can survive a server/database reset.

This is a locally runnable challenge submission with explicit consistency safeguards. Authentication/authorization, real payments, distributed job recovery, audit trails and production operational controls are not implemented. The import worker has one thread and ten waiting slots; jobs interrupted by restart require re-upload. Search performance and supported throughput have not been load-tested. The local database credentials in Compose are demonstration defaults.

Payment is simulated and always approved; no card details are collected. Do not expose product administration on a public network without adding access controls. The [decision records](docs/decisions/README.md) describe what would justify extending the design.

## Documentation map

| Document | Question it answers |
| --- | --- |
| [Business rules](docs/business-rules.md) | What is allowed, rejected or preserved? |
| [Use cases and API examples](docs/use-cases.md) | How do I exercise a workflow and interpret its response? |
| [Architecture](docs/architecture.md) | Where does each responsibility live, and how do transactions work? |
| [Decision records](docs/decisions/README.md) | Why were these choices made, and what alternatives were considered? |
| [Manual testing](docs/manual-testing.md) | How do I reproduce success, failures and a clean starting state? |

## Submission handoff

The challenge requires delivery through a GitHub repository. Repository creation/publication is still pending for this workspace; no repository URL is recorded here. Publish the source, Compose/Docker files, README, reviewer documents and both example CSV files, then provide the repository URL with the submission. Do not include local build output, browser data or environment secrets.
