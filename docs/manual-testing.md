# Manual evaluation guide

[Back to README](../README.md) · [Use cases and API commands](use-cases.md) · [Business rules](business-rules.md)

This guide describes tests for a reviewer to perform. The scenarios are not a claim of browser automation or performance benchmarking.

## Starting state

1. From the repository root, run `docker compose up --build -d` and wait for backend startup. A new database has no products.
2. Open `http://localhost:8080`, or the port configured through `ECOMMERCE_PORT`.
3. Use a clean browser session for a new cart. Browser-local cart state is independent of PostgreSQL.
4. Use fresh SKUs or the reset procedure below when repeating scenarios. Logical deletion does not free a SKU.

## First evaluation path

| Step | Action | Expected result |
| --- | --- | --- |
| 1 | Manage products → + Add product; name `Review Notebook`, SKU `REVIEW-NOTEBOOK`, price `12.50`, stock `5` | Product appears in the administration table |
| 2 | Edit its description and save | Updated description; SKU cannot be edited |
| 3 | Search `noteBOOK` in Shop | Case-insensitive result; clear search before browsing everything |
| 4 | Import `examples/products-valid.csv` | Job succeeds, 3 products added |
| 5 | Add two notebooks to Cart → Place order | Confirmation, order UUID, total `25.00`, stock reduced by 2 |
| 6 | Remove an unpurchased demo product | Hidden from search; SKU remains reserved |
| 7 | Import `examples/loanpro-products.csv` | Rejected with row errors; existing catalog unchanged |

Use [API examples](use-cases.md) if you want exact HTTP status codes and persisted idempotency behavior.

## Failure and consistency checks

| Scenario | Setup and action | Expected outcome |
| --- | --- | --- |
| Required fields | Submit a blank product name/SKU | Browser required-field check or server `400`; no product created |
| Reserved SKU | Create another product with an existing or deleted SKU | `409`; existing record unchanged |
| Stale edit | Read one version; update it; submit another update using the old version | `409`; second update does not overwrite the first |
| Repeat import | Upload the valid sample twice | Second job `REJECTED`; no duplicate products |
| Mixed valid/invalid rows | In a copy of the valid CSV, assign fresh SKUs to every row and change one price to `free` | Whole job `REJECTED`; no new products from the file |
| HTML/script input | Put `<script>alert(1)</script>` in a CSV text field or product name | Field error; entire CSV rejected or direct create returns `400` |
| Encoded markup | Use `&lt;script&gt;alert(1)&lt;/script&gt;` | Same rejection policy |
| Literal SQL-like data | Set a description to `'); DROP TABLE products; --` through Swagger | Accepted as text; product listing and table remain available |
| Ordinary punctuation | Use `O'Brien`, `R&D; supplies` or `2 < 5` as text | Accepted and rendered literally |
| Price changed | Add product to cart; edit price in another tab; submit old cart | `PRICE_CHANGED`; no purchase until review and resubmission |
| Insufficient stock | Submit quantity greater than current stock with a new key | `INSUFFICIENT_STOCK`; no order or deduction |
| Deleted cart item | Add to cart; delete the product; try checkout | `PRODUCT_UNAVAILABLE`; no partial purchase |
| Successful replay | Send identical cart twice with the same UUID key via curl/Swagger | Same order UUID, one stock deduction |
| Key reused for another cart | Change quantity after a successful request but reuse its key | `IDEMPOTENCY_CONFLICT` |
| Last item race | Two concurrent requests with distinct keys each buy the last item | One success; one stock conflict; inventory remains nonnegative |
| Interrupted import | Restart during unfinished work, then read its persisted job ID | Unfinished job becomes `INTERRUPTED`; re-upload required |

The last-item race is covered by backend integration tests; two sequential manual requests do not demonstrate concurrency. The restart case is timing-dependent for small files; do not interpret a job that already committed successfully as interrupted.

## Inspect local data

These commands are read-only and use the database inside Compose:

```sh
docker compose exec -T db psql -U ecommerce -d ecommerce -c "SELECT id, sku, stock, deleted, version FROM products ORDER BY sku;"
docker compose exec -T db psql -U ecommerce -d ecommerce -c "SELECT id, status, imported_count FROM import_jobs ORDER BY created_at;"
docker compose exec -T db psql -U ecommerce -d ecommerce -c "SELECT id, total FROM orders;"
```

For import failures, distinguish `REJECTED` validation errors from `FAILED` processing/database outcomes. Inspect service logs with `docker compose logs backend`.

## Reset local data

**Destructive local operation:** the following clears all products, orders, item snapshots, import jobs and checkout keys in this project's Compose database. It preserves tables and Flyway history. Stop application writers first; run it only when you intentionally want to discard local test data. This is not product deletion through the API.

```sh
docker compose stop frontend backend
docker compose up -d --wait db
docker compose exec -T db psql -U ecommerce -d ecommerce -v ON_ERROR_STOP=1 <<'SQL'
BEGIN;
TRUNCATE TABLE checkout_requests, order_items, orders, import_jobs, products RESTART IDENTITY;
COMMIT;
SELECT 'products' AS table_name, count(*) FROM products
UNION ALL SELECT 'orders', count(*) FROM orders
UNION ALL SELECT 'order_items', count(*) FROM order_items
UNION ALL SELECT 'import_jobs', count(*) FROM import_jobs
UNION ALL SELECT 'checkout_requests', count(*) FROM checkout_requests;
SQL
docker compose up --build -d
```

Expect zero rows in each listed business table. The backend then starts against the existing schema and empty data. Using `up --build` ensures the application includes the current source changes rather than a previously built image. If an import was interrupted by shutdown, its job/file are intentionally removed by this reset.

To delete the database volume and start schema migration from scratch instead, use the following alternative; it removes all Compose-managed volumes for this project:

```sh
docker compose down -v
docker compose up --build -d
```

Neither option clears browser storage. Before retrying UI checkout, use a new private browser session or run the following in the application tab's developer console and reload:

```javascript
localStorage.removeItem('market-cart')
localStorage.removeItem('market-key')
location.reload()
```

Storage belongs to the current origin, so a different frontend port has separate cart state. Resetting checkout keys also removes the server's ability to replay earlier test purchases.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| Port already allocated | Export `ECOMMERCE_PORT=8090`, then run Compose and use that port consistently |
| UI shows a connection error or `502` during startup | Inspect `docker compose ps` and backend logs; wait for startup, then refresh |
| Source behavior differs from the running app | Rebuild with `docker compose up --build -d`; a Java local build does not update an existing container image |
| SQL container is stopped | Run `docker compose up -d --wait db` before `psql` |
| Valid sample is rejected after an earlier import | Its SKUs are already reserved; reset intentionally or use new SKUs |
| Cart refers to missing products after reset | Clear the browser-local cart/key separately |
| Backend tests pass without database tests | Check skipped-test counts and rerun with Docker available |
| Very large upload gets an unfamiliar error body | Nginx and multipart transport limits can reject before application validation |

## Automated checks

Run the [README check commands](../README.md#checks-and-build) for repeatable unit/integration coverage. Testcontainers uses separate disposable databases, not this application database. Docker is required to exercise all PostgreSQL cases. Frontend unit tests do not replace the UI walkthrough above.
