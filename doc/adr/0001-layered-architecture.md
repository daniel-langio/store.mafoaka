# 0001. Layered architecture

Date: 2026-12-13. Status: Accepted.

## Context

All the code sits in one flat package, `com.mafoaka.store`. Controllers reach the repositories, hold business rules (checkout totals, order status, price limits) and throw Spring's `ResponseStatusException`. Entities are mutated through public fields.

## Decision

Features are migrated one at a time to this layout:

- `model`: immutable domain values.
- `repository`: ports, as interfaces on domain types. `repository/jpa`: Spring Data. `repository/implementation`: the `*RepositoryImpl` adapters.
- `service`: the use cases.
- `endpoint/rest/{controller,mapper,validator}`: HTTP only, with the models generated from `doc/api.yml`. The Thymeleaf and htmx controllers live beside them and call the same services.
- Business errors are the classes of `exception`, mapped to HTTP by `ApiExceptionHandler`.

A controller does no database access and holds no business rule.

## Consequences

Features still in the flat package (products, cart and checkout, orders and payments, downloads, images, favorites, site settings, accounts) are migrated later. Until then, they keep their current shape and routes.
