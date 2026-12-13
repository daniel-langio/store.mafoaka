# 0004. The existing routes keep working while the REST API is added under `/v1`

Date: 2026-12-13. Status: Accepted.

## Context

Some callers cannot change with a deploy: the Papi webhook (`/papi/notify`) is configured at Papi, the download links (`/download/{token}`) are already in customers' emails, the image URLs (`/img/{key}/{size}`) are in rendered pages, and the Thymeleaf and htmx templates post to the current paths. `CLAUDE.md`: renaming a path breaks its callers, so the old path stays until they switch.

## Decision

- The REST resources of `doc/api.yml` are served under `/v1`, with `page` and `pageSize` on every list.
- The current routes are kept as they are as legacy aliases of the same services: the HTML pages, the htmx fragments (`/cart`, `/products` with `HX-Request`), `/papi/notify`, `/download/{token}` and `/img/{key}/{size}`.
- The response of a legacy route does not change: the same HTML, headers (`HX-Redirect`) and status codes.

## Consequences

- No caller change is needed.
- Two entry points reach one service for a while.
- Removing a legacy alias is a later change, once its callers use `/v1`.
