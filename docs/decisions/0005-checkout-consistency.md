# ADR-0005: Transactional checkout with persistent idempotency

**Status:** Accepted

## Context

A buyer can retry after a lost response, two buyers can request the last item, and an administrator can change prices or stock while a cart is open. Client totals and button disabling cannot establish consistency.

## Decision

Require a UUID idempotency key and persist a canonical cart fingerprint. Reserve the key using bound PostgreSQL `ON CONFLICT DO NOTHING`; replay a matching successful result or reject reuse for a different cart. Lock products in deterministic UUID string order. Revalidate prices and stock, compute the total and commit order snapshots, reservation result and inventory deductions in one transaction. Require product versions for administration updates.

## Alternatives

- **In-memory deduplication:** loses protection across restart and cannot reliably coordinate processes.
- **Check stock then update without locks:** allows competing purchases to pass the same stale availability check.
- **Reserve at cart time:** can help long purchase workflows, but needs expirations, abandoned-cart cleanup and explicit reservation ownership.
- **Distributed inventory/payment saga:** needed when systems cannot share a transaction, but unnecessary for the current local simulated-payment workflow.

## Consequences

A successful retry returns the original order with no duplicate stock effect. Same-key competitors may wait for the owning database transaction. Deterministic lock order reduces deadlock risk; hot products can still contend, and the application has no custom lock-timeout/retry strategy. A changed price produces a reviewable conflict rather than silently charging a different total. Order snapshots preserve purchase data after catalog edits.

A reservation without an order can yield `CHECKOUT_IN_PROGRESS` if already committed; it is not the normal way a competitor sees the uncommitted key. Failed new attempts roll back the reservation with the rest of the transaction. There is no key-expiration/cleanup policy yet.

## Revisit when

A real payment provider or separate inventory service is introduced. Model pending/confirmed/failed payment states, reconciliation and reservation expiry before placing external calls inside a long-running database transaction.
