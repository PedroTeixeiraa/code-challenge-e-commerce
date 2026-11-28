# ADR-0004: Focused validators and a shared plain-text policy

**Status:** Accepted

## Context

CSV validation combines file structure, field syntax, duplicate state and catalog lookups. A single large validator hides those responsibilities. The supplied data also includes markup and SQL-looking text; the implementation needs an explicit content contract.

## Decision

Separate the streaming reader, structural checks, row rules, numeric parsers and catalog checks. Spring assembles ordered row-rule beans through constructor injection. Domain rules remain plain classes; per-file duplicate state lives in an invocation-local context. Use existing Jakarta Bean Validation for required/length rules and jsoup behind an exported `@PlainText` product constraint. Apply the content rule to CSV and direct product create/update.

The product fields are plain text. Reject markup with field errors instead of silently removing it. Preserve Unicode, comparisons, apostrophes and SQL-looking text. Check the original value and one entity-decoded pass. Query binding prevents SQL injection; React text rendering prevents treating stored values as HTML. These are complementary boundaries.

## Alternatives

- **One class with helper methods:** fewer files, but one central class still owns every rule and external concern.
- **Manual validator factory:** makes assembly explicit, but duplicates the composition already provided by Spring.
- **Regular-expression tag/SQL blacklists:** miss parser edge cases and reject legitimate data; they do not replace safe query/output handling.
- **Allow selected HTML using an HTML sanitizer:** appropriate for rich text, but the current product does not require formatted descriptions.

## Consequences

A new rule has a focused implementation, test seam and bean registration. There are more small files, with distinct interfaces for row, structural and catalog stages. jsoup is a maintained parsing dependency, not an assertion that all security risks are solved. Shared content policy prevents CSV/CRUD drift, while numeric CSV syntax can remain stricter than JSON conversion.

## Revisit when

Rich descriptions become a requirement. Define allowed markup and output contexts, then use a reviewed sanitization policy and browser regression coverage rather than loosening the plain-text validator ad hoc.
