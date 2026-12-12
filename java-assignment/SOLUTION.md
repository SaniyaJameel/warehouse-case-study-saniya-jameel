# Solution notes

What was implemented, the decisions behind it, and how it is tested.

## Run it

```sh
./mvnw verify            # compile, run all tests, enforce 80% line coverage
./mvnw quarkus:dev       # run locally (needs Docker for the PostgreSQL Dev Service)
```

- Coverage report: `target/jacoco-report/index.html`
- Health checks: `/q/health/live` and `/q/health/ready` (readiness includes the database)
- CI: `.github/workflows/ci.yml` runs `./mvnw verify` on every push and pull request

## Task 1 - Location

`LocationGateway.resolveByIdentifier` looks the identifier up in the fixed list and returns
`null` when it is unknown. The gateway is now a CDI bean so the use cases can inject it through
the `LocationResolver` port.

## Task 2 - Store: notify the legacy system only after commit

`StoreResource` no longer calls `LegacyStoreManagerGateway` directly. It fires a `StoreEvent`
inside the transaction, and `LegacyStoreSynchronizer` observes it with
`@Observes(during = TransactionPhase.AFTER_SUCCESS)`. The container delivers the event only
after a successful commit and drops it on rollback.

Two bugs were fixed on the way:
- `update` sent the request body to the legacy system instead of the saved entity (no id).
- `patch` checked the fields of the existing entity instead of the request, so a partial update
  did not work.

Known limit: if the legacy call itself fails after our commit, the change is not retried. A
transactional outbox would close that gap; it was left out as too much for this assignment.

## Task 3 - Warehouse

The package already followed ports and adapters, so the logic went into the use cases and the
REST and database classes stay thin.

| Operation | Rules |
|---|---|
| Create | required fields, capacity > 0, 0 <= stock <= capacity; business unit code not used by an active warehouse; location exists; location has a free warehouse slot; sum of capacities at the location stays within its maximum |
| Archive | sets `archivedAt` (soft delete, history is kept); an archived warehouse cannot be archived again |
| Replace | an active warehouse with that code must exist (404); new capacity >= current stock; new stock == current stock; then archive + create |

Decisions:
- **Replace reuses Archive and Create.** After the current warehouse is archived it no longer
  counts for the code or the location limits, so the normal creation rules apply unchanged. Both
  steps share one transaction; if creation fails, the archiving is rolled back.
- **Archived warehouses are invisible to the API.** Every `WarehouseStore` query returns active
  warehouses only. This is what makes reusing a business unit code safe.
- **`/warehouse/{id}` uses the database id** (as the provided IT test does with `/1`). The
  domain `Warehouse` got an `id` field for this; it is also what distinguishes the old and new
  record during a replacement.
- **Errors**: the domain throws `WarehouseValidationException` / `WarehouseNotFoundException`,
  and `WarehouseExceptionMapper` turns them into 400 / 404 as the OpenAPI file specifies.
- **201 on create**: the generated interface cannot carry a status annotation, so
  `WarehouseCreatedStatusFilter` sets the status the contract asks for.

Assumptions worth confirming with the business:
- "Maximum capacity" of a location is the total over all its warehouses (per the comment in
  `Location`).
- A business unit code of an archived warehouse may be used again by a new warehouse.
- The seed row MWH.001 (capacity 100 in ZWOLLE-001, maximum 40) already breaks the capacity
  rule. Existing data is not validated; the rules apply to new and replaced warehouses.

Known limit: the uniqueness and location checks read and then insert, so two simultaneous
requests could both pass. See QUESTIONS.md, answer 1, for the database constraint I would add.

## Bonus - Fulfilment assignments

`POST /fulfilment` with `{storeId, productId, warehouseBusinessUnitCode}`, `GET /fulfilment`
(optional `?storeId=`), `DELETE /fulfilment/{id}`.

The three limits are checked in `FulfilmentService` with two queries: the store's assignments
(at most 3 warehouses x 5 products = 15 rows, checked in memory for rules 1 and 2) and one
`count(distinct product)` for the warehouse. The warehouse is referenced by business unit code,
so an assignment survives a warehouse replacement.

Not handled: assignments are not removed when a store, product or warehouse is deleted or
archived.

## Other changes

- One `GlobalExceptionMapper` replaces the two identical mappers nested in `ProductResource` and
  `StoreResource`. Client errors (4xx) are logged as a warning line, server errors with stack
  trace.
  A database constraint violation (for example a duplicate store name) is answered with 409
  instead of a 500 that exposes the SQL error.
- `LegacyStoreManagerGateway` logs through the logger instead of `System.out` and
  `printStackTrace`.
- `quarkus-smallrye-health` for liveness and readiness endpoints.

## Testing

55 tests; 97% line and 90% branch coverage (generated OpenAPI classes excluded).

| Level | Classes | What they prove |
|---|---|---|
| Unit (no framework, no DB) | `LocationGatewayTest`, `Create/Archive/ReplaceWarehouseUseCaseTest`, `LegacyStoreManagerGatewayTest` | every business rule: accepted case, each rejection, and boundaries (capacity that exactly fills a location, archived warehouses not counting) |
| Endpoint (`@QuarkusTest`, HTTP + DB) | `WarehouseEndpointTest`, `StoreResourceTest`, `ProductEndpointTest`, `FulfilmentResourceTest`, `HealthCheckTest` | status codes, JSON, queries and transactions |

The use case tests use `InMemoryWarehouseStore`, a hand-written implementation of the
`WarehouseStore` port, instead of mocks: the tests read as behaviour ("given this warehouse
exists...") rather than as a list of expected calls.

Tests that guard the riskiest behaviour:
- `StoreResourceTest.createThatIsRolledBackDoesNotNotifyLegacySystem` (and the update variant):
  a unique-name violation makes the commit fail (409), and the mocked gateway must not have been
  called.
  With the original code this test fails.
- `WarehouseEndpointTest.failedReplacementKeepsCurrentWarehouseActive`: a replacement that fails
  after the archive step leaves the current warehouse active.

Endpoint tests share one database, so each test creates its own records (unique codes, its own
location) and none depends on execution order.

Tests run on in-memory H2 so that `./mvnw verify` works with no Docker. The provided
`WarehouseEndpointIT` (a `@QuarkusIntegrationTest` against the packaged app and PostgreSQL) had
its commented-out test enabled, but it is not part of the default build and was not run here.
