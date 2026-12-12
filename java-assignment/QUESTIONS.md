# Questions

Here we have 3 questions related to the code base for you to answer. It is not about right or wrong, but more about what's the reasoning behind your decisions.

1. In this code base, we have some different implementation strategies when it comes to database access layer and manipulation. If you would maintain this code base, would you refactor any of those? Why?

**Answer:**
```txt
The code base has three styles: Store uses Panache active record (the entity queries and
persists itself), Product uses a Panache repository injected into the resource, and Warehouse
uses a domain model behind a port (WarehouseStore) with a separate JPA entity (DbWarehouse).

I would not rewrite everything into one style, because the styles match how much logic each
module has. Product and Store are plain CRUD, and a port/adapter layer there would only add
mapping code. Warehouse has real rules (location limits, replacement, archiving), and the port
is what lets me unit test those rules in milliseconds with an in-memory store.

What I would change:
- Move Store from active record to a repository like Product. Static calls such as
  Store.findById() are hard to replace in tests and tie the resource to the persistence API.
  That leaves two styles with a clear rule: repository for CRUD, ports for business logic.
- Stop returning JPA entities from the Product and Store endpoints; use DTOs so a column
  change does not silently change the API.
- Enforce "one active warehouse per business unit code" in the database with a partial unique
  index (unique on businessUnitCode where archivedAt is null), and add a version column for
  optimistic locking. Today the uniqueness and location-limit checks are check-then-insert, so
  two concurrent requests can both pass.
- Replace drop-and-create plus import.sql with versioned migrations (Flyway) before production.
```
----
2. When it comes to API spec and endpoints handlers, we have an Open API yaml file for the `Warehouse` API from which we generate code, but for the other endpoints - `Product` and `Store` - we just coded directly everything. What would be your thoughts about what are the pros and cons of each approach and what would be your choice?

**Answer:**
```txt
Spec first (Warehouse): the YAML is the contract. It can be reviewed and shared with consumers
before any code exists, clients and mocks can be generated from it, and the build breaks if the
implementation drifts from it. The cost is a build step, generated code you cannot touch, and
less control. I hit this in the assignment: the spec says POST returns 201, but the generated
method returns the bean (200) and I could not annotate it, so I needed a small response filter.
The generated method names (createANewWarehouseUnit) are also awkward.

Code first (Product, Store): fast to write, full control, easy to debug. But the contract only
exists implicitly in the code, so an innocent refactor (renaming a field on an entity) can break
consumers without anyone noticing, and documentation tends to lag behind.

My choice: spec first for any API that other teams or systems consume, because there the
contract is the product. For internal or short-lived endpoints I would accept code first, but
generate the OpenAPI document from the code (quarkus-smallrye-openapi) and check it in CI so
changes to the contract are at least visible. In this code base I would move Product and Store
to the same spec-first flow, mainly for consistency.
```
----
3. Given the need to balance thorough testing with time and resource constraints, how would you prioritize and implement tests for this project? Which types of tests would you focus on, and how would you ensure test coverage remains effective over time?

**Answer:**
```txt
I prioritise by risk: where is a bug most likely and most expensive?

1. Unit tests on the use cases. This is where the business rules live (location limits,
   replacement, archiving). They run without a database through an in-memory WarehouseStore, so
   every rule gets a positive, a negative and a boundary case cheaply.
2. A smaller set of @QuarkusTest endpoint tests. These cover what unit tests cannot: HTTP status
   codes, JSON mapping, real queries and transaction behaviour. Two behaviours in this project
   can only be proven here: a failed replacement rolls back the archiving, and the legacy system
   is not called when a Store transaction rolls back.
3. Few, if any, full end-to-end tests. They are slow and brittle, so only the main happy path.

I would not spend time testing generated code, getters or framework behaviour.

To keep coverage effective over time:
- The 80% JaCoCo threshold is part of `mvn verify` and of the CI pipeline, so it cannot drop
  silently. I treat the number as a floor, not a goal; branch coverage of the use cases matters
  more than the total.
- Every bug fix starts with a test that reproduces it.
- Tests create their own data and do not depend on execution order, so they stay trustworthy.
- Tests currently run on H2 for speed and zero setup. Before production I would run the endpoint
  tests against PostgreSQL (Dev Services/Testcontainers) in CI, because SQL dialects differ.
```