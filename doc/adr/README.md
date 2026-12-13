# Architecture decision records

One file per decision: context, decision, consequences. A decision is replaced by a new record, never rewritten.

| # | Decision | Status |
|---|----------|--------|
| [0001](0001-layered-architecture.md) | Layered architecture | Accepted |
| [0002](0002-one-model-when-shapes-coincide.md) | One immutable class is the domain and the persistent model when their shapes coincide | Accepted |
| [0003](0003-keep-repository-ports.md) | Repositories are ports, even when the adapter only delegates | Accepted |
| [0004](0004-wire-format-unchanged.md) | The existing routes keep working while the REST API is added under `/v1` | Accepted |
| [0005](0005-single-bad-request-exception.md) | Errors are the exceptions of the `exception` package | Accepted |
