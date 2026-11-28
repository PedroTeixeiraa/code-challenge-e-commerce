# Business rules

[Back to README](../README.md) · [Use cases](use-cases.md) · [Architecture](architecture.md)

These are the implemented rules. Authentication, real payment processing, refunds and shipping are outside the current application.

## Products

| Field | HTTP JSON | CSV | Rule |
| --- | --- | --- | --- |
| Name | `name` | `name` | Required, nonblank, at most 200 characters |
| SKU | `sku` | `sku` | Required, nonblank, at most 100 characters; unique and immutable |
| Description | `description` | `description` | Optional plain text; no separate application character limit |
| Category | `category` | `category` | Optional free-text string, at most 200 characters; no category enum |
| Price | `price` | `price` | Required, nonnegative decimal; at most 17 integer and 2 fractional digits |
| Stock | `stock` | `stock` | Required integer from 0 to 2,147,483,647 |
| Weight | `weightKg` | `weight_kg` | Optional nonnegative decimal; at most 15 integer and 4 fractional digits |
| Version | `version` | Not accepted as a column | Current nonnegative version required for an update |

Prices are interpreted as USD because the brief does not specify a currency. Zero price, zero stock and zero weight are allowed. Missing weight is represented as `null`. Product prices and order monetary values are serialized as JSON strings to preserve decimal representation; stock/version remain numbers.

Name and SKU are trimmed before storage. HTTP field-length constraints apply to the submitted strings, including surrounding spaces. CSV fields are trimmed before validation; blank optional CSV fields become `null`. Direct JSON description/category values are preserved rather than normalized in the same way as CSV.

### Identity, updates and removal

- PostgreSQL enforces unique SKUs, including logically deleted records. Uniqueness is case-sensitive: `ABC` and `abc` are different SKUs.
- Updating a product requires all required product fields plus the latest version. This is a replacement-style `PUT`, not a partial patch; optional fields omitted from the request can be cleared.
- Changing the SKU returns `409`. Editing a stale version also returns `409`; reload the product before resubmitting.
- Successful edits, checkout inventory updates and logical deletion advance the product version.
- Delete hides the product from search and direct active-product lookup. A second delete returns `404`. The record and reserved SKU remain in the database.
- Order items retain the purchased name, SKU, quantity and price independently of later product changes.

## Search

`GET /api/products?query=&page=0&size=20` searches active products only.

| Aspect | Behavior |
| --- | --- |
| Fields | Name, SKU and category; description is not searched |
| Matching | Case-insensitive substring, with trimmed query text |
| Empty query | All active products |
| Literal characters | `%`, `_`, `!` and backslash do not become user-controlled SQL wildcards |
| Ordering | Case-insensitive product name, then product UUID |
| Pagination | Zero-based `page`, default 0; `size` defaults to 20 and must be 1–100 |
| Offset bound | `page * size` must fit a signed 32-bit integer; invalid pagination returns `400` |
| Response | `content`, `number`, `size`, `totalElements`, `totalPages` |

The UI requests 12 products per page. This search is not fuzzy, relevance-ranked or accent-insensitive search.

## CSV imports

### File format

Use UTF-8 with no byte-order mark and this exact header order:

```csv
name,sku,description,category,price,stock,weight_kg
```

- File contents must be between 1 and **5,000,000 bytes**. Request transport limits also apply.
- At most **10,000 nonempty data records** are processed. The header does not count.
- Blank records, including a seven-field row containing only whitespace, are skipped.
- Every nonempty data record must have seven fields, including empty optional fields.
- Quoted commas, doubled quotes and multiline quoted values are supported by Apache Commons CSV.
- Numeric CSV syntax is digits with an optional decimal fraction, using `.`. Currency symbols, signs, exponent notation and thousands separators are rejected. Stock uses digits only.
- Duplicate detection uses trimmed, case-sensitive SKUs. The first nonempty SKU reserves its position within the file even if another field on that row is invalid.
- Existing catalog SKUs, including logically deleted products, are rejected. Imports create products; they never update them.

### Errors and atomicity

Structural checks run before field checks for each row. Invalid-width rows are not passed to field validators. A missing/wrong header ends validation; the first record beyond the limit ends record processing. Applicable field errors are collected rather than stopping at the first invalid field.

Errors contain `line`, `sku`, `field` and `message`. Line numbers identify the physical start of the CSV record, including after multiline fields. Line `0` denotes a general file error; header errors use line `1`. Errors are sorted by physical line, retaining rule order within a row.

A validation error anywhere rejects the entire batch. Successful product creation and the job's `SUCCEEDED` update commit in the same transaction. Catalog prechecks improve the error response, while database uniqueness constraints handle races with other writes. A late database conflict rolls back the batch and marks the job failed.

### Job lifecycle

| State | Meaning | Terminal? |
| --- | --- | --- |
| `QUEUED` | Job/file stored and waiting for the in-process worker | No |
| `PROCESSING` | Worker is reading and validating | No |
| `SUCCEEDED` | Products and imported count committed | Yes |
| `REJECTED` | Validation errors; no products created | Yes |
| `FAILED` | Processing/database failure or queue capacity rejection; no successful batch committed | Yes |
| `INTERRUPTED` | Startup found an unfinished job from a previous process | Yes |

`POST /api/imports` returns `202` and the current job view; a fast job may already have advanced beyond `QUEUED`. Poll `GET /api/imports/{id}`. The worker has one processing thread and ten waiting slots. A full queue records a failed job rather than silently losing it.

Upload bytes are cleared on terminal outcomes. Job outcomes/errors remain queryable. On backend startup, unfinished `QUEUED`/`PROCESSING` jobs are marked `INTERRUPTED` and their uploads cleared. There is no automatic retry, distributed lease or multi-instance worker coordination.

## Product text and security

Name, SKU, description and category share a plain-text policy in CSV and direct product create/update:

- Reject HTML elements, comments and incomplete tags, including scripts, event-bearing elements, SVG and iframes.
- Check both the supplied text and one HTML-entity-decoded pass; encoded markup such as `&lt;script&gt;` is rejected.
- Reject invalid content with a field error. Do not silently strip tags, rewrite the stored value or store HTML-escaped text as a substitute for validation.
- Preserve ordinary Unicode, apostrophes, comparison text such as `2 < 5`, entity-like text such as `R&D;`, and SQL-looking text as literal data.

jsoup parses the value locally without fetching URLs. The validator checks that parsing yields only text and preserves the entity-decoded text, which also detects incomplete or ignored tags without relying on parser error-message strings or a bounded error list.

SQL injection prevention is query parameter binding in JPQL/native SQL, not keyword filtering. React inserts product values and import errors as text children, not raw HTML. Nginx adds a restrictive Content Security Policy and content/referrer headers to the static storefront; the separate API/Swagger proxy locations do not inherit those storefront headers. Input validation does not replace output escaping or access controls.

## Cart and checkout

- A cart contains 1–100 distinct product entries. Each requires a product UUID, positive integer quantity and a nonnegative displayed unit price with at most two fractional digits.
- The frontend stores the cart and active idempotency key in browser `localStorage`; it does not reserve inventory when adding an item.
- The backend uses current catalog prices and stock. It ignores client-computed totals.
- Products are locked individually in deterministic UUID string order before inventory validation. Unavailable products, insufficient stock or changed prices reject the whole checkout.
- The total cannot exceed `99999999999999999.99`. Monetary calculations use `BigDecimal`, not binary floating point.
- Order header, immutable item snapshots, checkout reservation/result and stock deductions commit together. A rejected checkout leaves no partial order or inventory deduction.
- Payment is simulated and always approved. There is no external provider call, card storage, shipping charge or tax calculation.

### Idempotency

Every checkout request requires a client-generated UUID in `Idempotency-Key`.

| Situation | Result |
| --- | --- |
| New key + valid cart | `200`, new order and one stock deduction |
| Used key + same successful cart | `200`, original stored order, no new deduction |
| Used key + different cart | `409 IDEMPOTENCY_CONFLICT` |
| Previously committed reservation without an order | `409 CHECKOUT_IN_PROGRESS` |
| Invalid/rejected checkout | Transaction rolls back, including its new reservation |

The request fingerprint sorts items and normalizes decimal price representation. Item order and `10.0` versus `10.00` do not make a different cart; product, quantity or price changes do.

Concurrent inserts for the same key are serialized by PostgreSQL's conflict-safe insert. A competing transaction waits for the owner; after commit it can replay or reject the winning request. It does not normally observe an uncommitted reservation as an immediate `CHECKOUT_IN_PROGRESS` response.

The UI keeps the key for retries of an unchanged attempt and generates a new key when the cart changes or updated prices are accepted. A successful replay remains the historical order even if products are subsequently edited or removed.

### Checkout errors

| Code | HTTP | Expected action |
| --- | --- | --- |
| `INVALID_CHECKOUT` | `400` | Correct cart fields/items |
| `PRODUCT_UNAVAILABLE` | `409` | Remove the unavailable item |
| `INSUFFICIENT_STOCK` | `409` | Reduce quantity or remove the item |
| `PRICE_CHANGED` | `409` | Review returned prices, accept them and submit the revised cart |
| `ORDER_TOTAL_EXCEEDED` | `409` | Reduce the total |
| `IDEMPOTENCY_CONFLICT` | `409` | Use a new key for a new cart |
| `CHECKOUT_IN_PROGRESS` | `409` | Retry the unchanged attempt later or inspect the stored reservation |

Malformed JSON, missing headers and UUID conversion failures can be handled by Spring before application validation; do not assume every `400` uses the application checkout error body.
