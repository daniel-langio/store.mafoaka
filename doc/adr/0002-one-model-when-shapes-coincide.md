# 0002. One immutable class is the domain and the persistent model when their shapes coincide

Date: 2026-12-13. Status: Accepted.

## Context

`Product`, `OrderRecord`, `Download`, `Favorite` and `ProductImage` are entities whose columns are exactly their domain fields. A separate domain class with a mapper would copy every field in both directions.

Options considered: keep two classes per aggregate; generate the copy (MapStruct); use one class for both; change the persistence technology (Spring Data JDBC, jOOQ) so that immutable objects map directly.

## Decision

When the database shape and the domain shape are the same, one class is both. It is an `@Entity` in `model`, with final fields, fluent accessors, `toBuilder()`, a protected no-argument constructor for JPA, and equality on the id. A change is a copy saved over the same id (`order.toBuilder().status(PAID).build()`).

A separate entity class and a mapper stay where the shapes really differ.

## Consequences

- No field-by-field mappers for these aggregates.
- The domain imports `jakarta.persistence` (metadata only).
- Renaming a field of a json column changes the stored format and needs a migration.
- A value that must never be null is guaranteed by its accessor, not by a constructor: Hibernate fills final fields by reflection.
