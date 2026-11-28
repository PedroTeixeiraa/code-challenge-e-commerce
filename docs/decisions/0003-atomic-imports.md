# ADR-0003: Asynchronous imports with atomic publication

**Status:** Accepted

## Context

The provided CSV includes invalid data. A user needs useful row errors and a predictable catalog outcome. Parsing/validation should not hold the upload request open for the entire processing workflow.

## Decision

Persist a job and its upload, then process it on one executor thread with ten waiting slots. Validate the file and catalog reservations before product writes. Commit all imported products and the successful job outcome in one JPA transaction. Reject an invalid file as a whole. Persist terminal outcomes and clear uploaded bytes; mark unfinished jobs interrupted at startup.

## Alternatives

- **Synchronous processing:** fewer moving parts, but couples validation duration to the HTTP request and provides no persisted status workflow.
- **Partial row acceptance:** imports useful rows sooner, but complicates corrections/retries and makes a rejected file's catalog effects harder to predict.
- **Durable broker/staging tables:** enable recovery, multiple workers and larger data sets, with additional infrastructure and coordination.

## Consequences

Users can poll a job and know that validation failures publish no products. The executor is not durable; interrupted jobs require re-upload. Queue rejection records a failed job. The 5,000,000-byte and 10,000-record limits bound the current use case; they are not throughput guarantees. This worker must not be treated as coordinated multi-instance job processing.

The success transaction uses `TransactionTemplate` because a private callback invoked by the executor does not enter a Spring transactional method proxy. Cross-feature product operations join that transaction through `ProductCatalog`.

## Revisit when

Requirements include automatic recovery, multiple backend instances, substantially larger files, progress-by-batch or resumable processing. Introduce explicit job ownership and staging/publication semantics before changing the atomic user contract.
