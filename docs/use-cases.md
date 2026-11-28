# Use cases and API examples

[Back to README](../README.md) · [Business rules](business-rules.md) · [Manual testing](manual-testing.md)

Run the Compose application first. Commands below use POSIX shell syntax, `curl` and **Python 3** to extract real IDs/versions; Python is only a convenience for these examples, not a runtime requirement. Swagger UI is an alternative if you prefer not to use a shell.

Start from a clean database or use fresh SKUs. Run commands from the repository root in the same shell. Responses and totals shown below assume no other process edits the example products.

```sh
BASE_URL=http://localhost:8080
```

Use your configured frontend port if it differs. `curl -i` shows HTTP status and headers. Capture examples omit `-i` so their output is JSON that Python can parse; run the corresponding read request with `-i` when you want headers.

## UC-01: Create and find a product

**Goal:** An administrator adds a purchasable item. **Precondition:** `REVIEW-NOTEBOOK` is not reserved, including by a deleted product.

```sh
PRODUCT=$(curl -fsS "$BASE_URL/api/products" \
  -H 'Content-Type: application/json' \
  --data '{"name":"Review Notebook","sku":"REVIEW-NOTEBOOK","description":"Plain paper notebook","category":"Stationery","price":"12.50","stock":5,"weightKg":0.25}')
PRODUCT_ID=$(printf '%s' "$PRODUCT" | python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])')
printf '%s\n' "$PRODUCT"
curl -i "$BASE_URL/api/products/$PRODUCT_ID"
curl -i --get "$BASE_URL/api/products" --data-urlencode 'query=notebook' --data 'page=0' --data 'size=20'
```

Creation returns **201**. The product response contains `id`, `name`, `sku`, `description`, `category`, string `price`, numeric `stock`, optional `weightKg` and numeric `version`. Search returns **200** with a page wrapper, not a bare product array.

Invalid fields return **400** with `message` and an `errors` map. Duplicate/reserved SKU returns **409** with a message. The UI equivalent is **Manage products → + Add product → Save product**, followed by **Search**.

## UC-02: Edit with a version

**Goal:** Update product details without overwriting a concurrent change. **Precondition:** UC-01 created the active product.

Read the current version immediately before updating:

```sh
CURRENT=$(curl -fsS "$BASE_URL/api/products/$PRODUCT_ID")
VERSION=$(printf '%s' "$CURRENT" | python3 -c 'import json,sys; print(json.load(sys.stdin)["version"])')
UPDATE_BODY=$(printf '{"name":"Review Notebook","sku":"REVIEW-NOTEBOOK","description":"Updated notebook description","category":"Stationery","price":"12.50","stock":5,"weightKg":0.25,"version":%s}' "$VERSION")
curl -i -X PUT "$BASE_URL/api/products/$PRODUCT_ID" \
  -H 'Content-Type: application/json' --data "$UPDATE_BODY"
```

Expect **200** and a newer version. Repeating this exact `PUT` body after success returns **409** because the version is stale. Reload before retrying; do not change the SKU. Omitting `version` returns **400**.

The UI opens the current record with **Edit** and submits its version. After a conflict, close/reload the product before trying again. This endpoint replaces fields; send every required value.

## UC-03: Import a valid file

**Goal:** Create multiple products with one upload. **Precondition:** the `DEMO-` sample SKUs are not already reserved.

```sh
JOB=$(curl -fsS "$BASE_URL/api/imports" -F 'file=@examples/products-valid.csv;type=text/csv')
JOB_ID=$(printf '%s' "$JOB" | python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])')
printf '%s\n' "$JOB"
curl -i "$BASE_URL/api/imports/$JOB_ID"
```

The upload returns **202**. Repeat the final `GET` while status is `QUEUED` or `PROCESSING`. A successful terminal view has this shape (illustrative UUID):

```json
{
  "id": "c2f9c0fa-9375-4668-b07a-741965a09ed0",
  "status": "SUCCEEDED",
  "errors": [],
  "importedCount": 3
}
```

Refresh the catalog and search for `DEMO-`. The UI equivalent is **Import → Choose a CSV file → Import products**; the page polls the job automatically.

## UC-04: Understand a rejected import

**Goal:** Find invalid records without partially changing the catalog.

```sh
JOB=$(curl -fsS "$BASE_URL/api/imports" -F 'file=@examples/loanpro-products.csv;type=text/csv')
JOB_ID=$(printf '%s' "$JOB" | python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])')
curl -i "$BASE_URL/api/imports/$JOB_ID"
```

Poll until terminal. Expect **REJECTED**, zero imported products, and errors identifying the row/field. Previously existing products are unaffected. Uploading `products-valid.csv` a second time also rejects it due to reserved SKUs.

For malformed CSV, invalid UTF-8 or missing header, expect file-level errors rather than a field conversion guess. An example error shape is:

```json
{
  "line": 3,
  "sku": "BAD-PRICE",
  "field": "price",
  "message": "Expected nonnegative decimal with at most 2 fractional digits"
}
```

Accepted HTTP submission and successful import are different events: inspect job status, not just `202`.

## UC-05: Purchase and safely retry

**Goal:** Purchase an active product once despite retries. **Preconditions:** UC-01/UC-02 product is active, price is `12.50`, stock is at least 2. Do this before the deletion example.

```sh
CHECKOUT_KEY=$(python3 -c 'import uuid; print(uuid.uuid4())')
CART_BODY=$(printf '{"items":[{"productId":"%s","quantity":2,"unitPrice":"12.50"}]}' "$PRODUCT_ID")
curl -i "$BASE_URL/api/orders" \
  -H 'Content-Type: application/json' -H "Idempotency-Key: $CHECKOUT_KEY" \
  --data "$CART_BODY"
```

Expect **200**, a new order UUID, string total **`25.00`**, and item snapshots. Stock decreases by 2. Payment is simulated; no payment details are sent.

Repeat the same command with the **same key and cart body**. Expect **200** and the **same order ID**, without another stock deduction. Changing quantity or price while keeping that successful key returns **409 `IDEMPOTENCY_CONFLICT`**. For a new cart, generate a new key.

The UI equivalent is **Shop → Add to cart → Cart → Place order**. Browser storage preserves the current attempt across reloads; successful checkout clears the cart and creates a new key for the next purchase.

## UC-06: Handle a price change or stock conflict

**Goal:** Let the buyer resolve changed conditions before a purchase commits.

1. Add an item to the cart.
2. In another tab, change its catalog price through **Manage products**.
3. Submit the original cart. Expect **409 `PRICE_CHANGED`** with current prices; no order or stock change is committed.
4. In the UI, select **Accept updated prices**, review the total and place the revised order. The revised cart gets a new idempotency key.

An illustrative conflict body is:

```json
{
  "code": "PRICE_CHANGED",
  "message": "Prices have changed. Review them before placing your order.",
  "items": [
    {
      "productId": "fcb02312-d8bc-4c81-ae98-1000b58b578f",
      "unitPrice": 15.00
    }
  ]
}
```

The UUID above is illustrative; use the real product ID for requests. Price-change entries use numeric `unitPrice`; successful order/item monetary fields use strings.

To exercise stock rejection, submit a quantity above current stock with a fresh key. Expect **409 `INSUFFICIENT_STOCK`** and no partial write. If the product was deleted, expect **409 `PRODUCT_UNAVAILABLE`**. If multiple conditions are invalid, do not assume a particular conflict beyond the validation sequence documented in the source.

## UC-07: Reject markup and preserve literal text

**Goal:** Enforce plain-text product content without treating ordinary punctuation as executable instructions.

```sh
curl -i "$BASE_URL/api/products" -H 'Content-Type: application/json' \
  --data '{"name":"<script>alert(1)</script>","sku":"REVIEW-UNSAFE","price":"1.00","stock":1}'
```

Expect **400**, with an error body such as:

```json
{
  "message": "Invalid product",
  "errors": {
    "name": "HTML markup is not allowed; use plain text"
  }
}
```

The same policy covers CSV fields, descriptions and categories. Encoded markup is also rejected. Ordinary text such as `O'Brien`, `R&D; supplies`, `2 < 5`, or `'); DROP TABLE products; --` is allowed as literal product text. Database query parameter binding and React text rendering prevent interpreting those values as SQL or HTML instructions. This is not a claim that input validation replaces all security controls.

## UC-08: Remove a product and verify SKU reservation

**Goal:** Hide a product without reusing its historical identity. **Precondition:** previous purchase examples are complete.

```sh
curl -i -X DELETE "$BASE_URL/api/products/$PRODUCT_ID"
curl -i "$BASE_URL/api/products/$PRODUCT_ID"
```

Expect **204**, then **404**. Search no longer returns the product. Repeating UC-01 creation with `REVIEW-NOTEBOOK` returns **409**. Previously purchased item snapshots and order replays remain valid.

## Error response reference

| Source | Shape |
| --- | --- |
| Product field validation | `{"message":"Invalid product","errors":{"field":"reason"}}` |
| Product conflict/not found | `{"message":"reason"}` |
| Import outcome | `{"id":"uuid","status":"...","errors":[],"importedCount":0}` |
| Checkout application failure | `{"code":"...","message":"...","items":[]}` |

Raw HTTP/framework errors (invalid JSON/UUID, missing required headers, transport upload rejection) may have different bodies. Use the HTTP status first; do not assume application error envelopes for every request rejected before the controller.
