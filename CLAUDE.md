# API guidelines

Apply to every new or changed endpoint. The contract is `doc/api.yml`.

- Version the API: every REST path starts with `/v1`, never an unversioned path.
- Paginate every list endpoint with `page` and `pageSize`; never return an unbounded list.
- Paths are kebab-case only (`/v1/site-settings`), never camelCase.
- Keep request and response coherent: an endpoint that takes a list returns a list (one result per item), one that takes an object returns an object. `doc/api.yml` must match the controller.
- Renaming an existing path breaks its callers: keep the old path until they switch. The callers are the Papi webhook (`/papi/notify`, configured at Papi), the download links already emailed (`/download/{token}`), the image URLs stored in pages (`/img/{key}/{size}`), and the htmx templates.

# Architecture

Follow the ADRs of `doc/adr` for every new feature and for the remaining refactor: layered `model` (immutable), `repository` (ports), `service`, `endpoint/rest/{controller,mapper,validator}`, errors from the `exception` package. The code is still flat in `com.mafoaka.store`; it is migrated feature by feature (products, cart and checkout, orders and payments, downloads, images, favorites, site settings, accounts), never rewritten in its old style.

The server-rendered pages (Thymeleaf and htmx) are HTTP only: they call the same services as the REST controllers and hold no business rule.

When a subject has more than one class in a package, they go in a dedicated sub-package of the logical tree named after the subject: several order classes in `model` live in `model/order`, not loose in `model` (same for `endpoint/rest/validator/order`, `service/order`...).

# Review conventions

Do not only keep the existing conventions: fix what is wrong as you touch it.

API contract (`doc/api.yml`):
- A REST endpoint returns a resource, never a message: deleting returns the deleted resource (and its date).
- Never rename an existing `operationId`: generated clients use it as the function name.
- Document every status the code returns (400, 401, 403, 404, 410...) with a specific cause (bad signature, not the owner), never a generic "Operation not permitted".
- Reuse an existing component with `$ref` (inheritance or composition); no new component when one fits.
- Paths and operations are named after the domain, in the verb's meaning: POST creates (`createX`), GET retrieves an existing resource and never computes.
- Describe every new resource and format: capitalised sentences, lower-case formats, UUID with a real example, price in Ariary.

Code:
- No `Map<String, String>` or other raw generic structure to carry a business notion: create a class for it.
- Make immutable what can be (records, `final`, constructor injection of `@Value`), and avoid side effects: save a copy with the new properties instead of mutating (an order is not mutated field by field, `status` included).
- Smallest scope: `private` by default, no `public` constants, static imports where they read better.
- No static helper methods holding logic: make a bean (`@Component`).
- Rest classes (`ResponseEntity`, rest models) stay in the controller and rest package: services use domain classes and a mapper (`toRest`, `toDomain`).
- No checked exception leaking: wrap it in an unchecked one. Never catch a generic `Exception`; use a specific exception mapped to the right status (`IllegalStateException` is a 500, not a 400).
- Be defensive: validators handle null even under `@RequestBody`; handle the empty `Optional` first (`NotFoundException`).
- Never hard delete: soft delete by disabling.
- Every table an entity uses must be created by at least one Flyway migration of `src/main/resources/db/migration`: a new or changed `@Entity` comes with its migration.
- Never return a secret as is: show the first 4 and last 4 characters of a key. A download token or a notification token is never logged or returned to anyone but its owner.
- Check authorization both ways: an admin may act on others, anyone else only on their own, with a specific `ForbiddenException` message.
- Return directly: no temporary variable, no `else` after a `return`; prefer `stream().map()`.
- Spell names right and capitalise a constant only if it is one.
- Be explicit on variable naming: a name says what it holds, and for a map what it maps to what (`FILE_EXTENSION_BY_CONTENT_TYPE`, not `EXTENSIONS`), with no vague plural or abbreviation. An owner is `ownerId`, not `owner`, and a repository finder is named after the field it uses (`findByToken` when the key is a token, not `findById`).
- Comment only what the code cannot say: no javadoc on a port that repeats its method names, and no paragraph in a javadoc that points to an ADR.

Tests:
- `mock(X.class)` when possible, `randomUUID()` inside each test instead of constants, and no `any()` when the argument is known.
- Capture an event or argument and assert with `equals` on the expected value; `assertDoesNotThrow` when needed.
- Cover each access rule: a seller deletes their own product and cannot delete another's.
- Every commit keeps at least 90% line coverage of the code it adds or changes.

# Commits

One commit per subject: never mix versioning, renames, pagination or docs of another subject in the same commit. Docs follow the subject they describe.

A commit message is affirmative: it says what the commit does (`fix: name the cors registration bean corsFilterRegistration`), never what it avoids, never a negation, never a contrast between what to do and what not to do.

# Before a push

The only workflow is `.github/workflows/deploy.yml`: on every push to `main` it builds the image (tests skipped) and deploys to Cloud Run. Run the tests locally (`./mvnw test`) before pushing, then commit and push, then follow the run with `gh run watch` or `gh run view`.

# After a push

Wait for the run to finish. If it fails, find the cause in its logs, fix it and push again, until the deploy succeeds.

Then check the pushed code against `doc/adr` (layers, immutable model, ports, exceptions, wire format) and fix what does not follow it.
