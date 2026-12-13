# 0005. Errors are the exceptions of the `exception` package

Date: 2026-12-13. Status: Accepted.

## Context

Controllers and services throw `ResponseStatusException` directly, or `IllegalArgumentException` caught by the controller to rebuild a form with its message (`Accounts.register`, `ImageStore.save`, `FileStore.save`).

## Decision

Business and validation errors are `BadRequestException`, `NotFoundException`, `ForbiddenException`, `UnauthorizedException`, `GoneException` and the other classes of `exception`, mapped by `ApiExceptionHandler` to the error models of `doc/api.yml`. A helper that only wraps `new XxxException(message)` is not written. The form pages catch the specific exception to render the message.

## Consequences

- The status codes do not change.
- `ResponseStatusException` is replaced feature by feature during the migration.
