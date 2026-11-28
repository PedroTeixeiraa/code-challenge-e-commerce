# ADR-0007: USD decimal pricing and simulated payments

**Status:** Accepted

## Context

The brief specifies decimal prices and explicitly permits fake payment. It does not define currency, tax, shipping, payment states or provider integration.

## Decision

Treat prices as USD and label the UI accordingly. Use `BigDecimal` and PostgreSQL `NUMERIC(19,2)` for price/total arithmetic, and integer cents with `BigInt` for frontend calculations. Successful order monetary values are JSON strings. Recompute totals from current server prices; never trust the displayed client total. Simulate approval without collecting card details.

## Alternatives

- **Binary floating point:** convenient, but unsuitable for exact cents arithmetic.
- **Multi-currency model:** requires currency identifiers, minor-unit/rounding rules and explicit conversion behavior absent from the brief.
- **Real payment provider:** adds credentials, asynchronous outcomes, reconciliation, refunds and compliance scope beyond the requested fake payment.

## Consequences

Totals are deterministic for the implemented quantity/price model. Zero prices are valid. There is no tax, shipping, currency conversion or declined-payment flow. Monetary response formats are deliberate and clients must handle strings; price-change conflict entries currently use JSON numbers.

## Revisit when

Currency or external payment requirements become explicit. Define money/currency contracts and order/payment lifecycle first, and keep provider secrets outside source control.
