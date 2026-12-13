# 0003. Repositories are ports, even when the adapter only delegates

Date: 2026-12-13. Status: Accepted.

## Context

With one class for the domain and the persistent model (see 0002), the `*RepositoryImpl` adapters are thin: they delegate to Spring Data.

## Decision

Services depend on the interfaces of `repository`, never on Spring Data. The `*RepositoryImpl` adapters stay and translate the domain's paging (`page` from 1, a bounded `pageSize`) and ordering to Spring Data's.

## Consequences

- Services are unit tested with a mocked port, without Spring or a database.
- The persistence technology can change behind the port.
- One more class per aggregate, accepted as the price of those two points.
