# FulfillFlow

A backend-heavy e-commerce fulfillment platform: orders, inventory reservation,
payment, shipping, returns, inspection and refunds, built as a modular monolith
with Java and Spring Boot.

The full plan lives in [`ROADMAP.md`](ROADMAP.md); sprint-by-sprint status lives
in [`PROGRESS.md`](PROGRESS.md).

## Stack

| Area | Choice |
|---|---|
| Language / runtime | Java 25 |
| Framework | Spring Boot 4.1 (Web MVC, Data JPA, Validation) |
| Database | PostgreSQL 17, Flyway migrations |
| Testing | JUnit 5, Mockito, AssertJ, Testcontainers |
| Formatting | Spotless |

## Running it

```bash
docker compose up -d          # PostgreSQL on :5432
mvn spring-boot:run           # app on :8080
```

Health check: `GET /actuator/health`.

```bash
mvn clean verify              # build + full test suite (needs Docker)
mvn test -Dtest=ClassName     # a single test class
mvn spotless:apply            # format
```

The integration tests start their own PostgreSQL container via Testcontainers,
so Docker must be running — but you do not need `docker compose up` for them.

## Module layout

```text
com.ozanalpkaya.fulfillflow
├── customer      customers
├── product       products and variants (SKU lives on the variant)
├── warehouse     warehouses
├── inventory     stock per variant per warehouse, movements
├── order         orders and order lines
└── common        error model, health
```

Each module owns its domain, repositories, application services and controllers.
**A module never touches another module's repository** — cross-module reads go
through the owning module's application service and come back as a summary
record (`WarehouseSummary`, `ProductVariantSummary`), never as an entity.

## Inventory API

Stock is tracked per **product variant** per warehouse, not per product — the
variant is the stockable unit, since that is what carries the SKU.

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/inventory-items` | stock a variant in a warehouse |
| `GET` | `/api/inventory-items/{id}` | current stock |
| `GET` | `/api/inventory-items?warehouseId=&productVariantId=` | query stock |
| `POST` | `/api/inventory-items/{id}/stock-in` | increase stock |
| `POST` | `/api/inventory-items/{id}/stock-out` | decrease stock |
| `POST` | `/api/inventory-items/{id}/adjustment` | set an absolute quantity |
| `GET` | `/api/inventory-items/{id}/movements` | audit trail |

Errors come back as RFC 7807 Problem Details.

### Concurrency model

`InventoryItem` carries a JPA `@Version`. Two concurrent stock changes on the
same row are resolved like this:

```text
Thread A: +10 ─┐
Thread B: +10 ─┘  both read version 0

A commits              -> version 1
B fails the version check
B backs off, re-reads version 1, re-applies -> version 2

final availableQuantity = 20, two movement rows
```

`InventoryStockUpdater` performs one attempt inside a transaction;
`InventoryService` wraps it in a bounded retry (5 attempts, jittered backoff)
that runs *outside* any transaction, because each retry has to re-read the row in
a fresh one. If the budget runs out the caller gets `409 Conflict`. Business
failures such as insufficient stock are never retried.

Invariants:

* stock can never go below zero (enforced in the entity *and* by a database
  `CHECK` constraint),
* one `(warehouse, product variant)` pair can hold only one inventory row
  (unique constraint),
* every applied stock change writes exactly one `inventory_movements` row.

## Order API

An order is an **intent to buy** — creating one does not touch stock. Reserving
inventory is a separate step (Sprint 4).

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/orders` | place an order |
| `POST` | `/api/orders/{id}/items` | add a product to an order still in `CREATED` |
| `GET` | `/api/orders/{id}` | order with its line snapshots |
| `GET` | `/api/orders?customerId=&page=&size=` | a customer's orders, paged |
| `POST` | `/api/orders/{id}/reserve` | hold stock for the order |
| `POST` | `/api/orders/{id}/cancel` | cancel an order, releasing any held stock |

### Price snapshots

An order line stores the SKU, product name, unit price and currency **as they
were when the order was placed**. Repricing the catalogue afterwards never
rewrites an existing order:

```text
variant priced 100.00  ->  order placed, 2 units  ->  line 100.00, total 200.00
variant repriced 200.00                           ->  line 100.00, total 200.00
next order placed                                 ->  line 200.00
```

The request carries no prices at all — only variant ids and quantities — so a
client cannot influence what an order costs. The total is always the server-side
sum of the line totals.

### Status lifecycle

```text
CREATED ──> INVENTORY_RESERVED ──> CONFIRMED ──> SHIPPED ──> DELIVERED
   │               │   │              ▲
   │               │   └─> PAYMENT_FAILED
   │               │              │
   └───────────────┴──────────────┴──> CANCELLED
```

`OrderStatus` owns this table and rejects any move that is not on it, so an
invalid transition fails in the domain rather than in a service. `CANCELLED` and
`DELIVERED` are terminal. An order also refuses new lines once it has left
`CREATED`.

Other invariants: at least one line; quantity > 0; a variant cannot appear twice
on one order; all lines share one currency; the customer must be active; and the
variant must be active *and* belong to an `ACTIVE` product.

## Inventory reservation

Reserving does not move stock out of the warehouse — it moves units from the
available pool to the reserved pool, so the total held is unchanged:

```text
available 10, reserved 0
        │
        ├── reserve 3   ->  available 7,  reserved 3
        ├── release 3   ->  available 10, reserved 0   (order cancelled)
        └── confirm 3   ->  available 7,  reserved 0   (units shipped out)
```

A reservation covers **every line of an order or none of them**. Availability is
checked for all lines before any stock moves, so a short line later in the order
cannot leave earlier ones half-held. If stock is short the order is cancelled and
the caller gets `409`.

### Why pessimistic locking here, when stock edits use optimistic

| | stock edit (Sprint 2) | reservation (Sprint 4) |
|---|---|---|
| Rows touched | one | every line of the order |
| On conflict | retry that one row | redo the entire transaction |
| Under contention | one cheap retry | retry storms, possible livelock |
| Choice | `@Version` + bounded retry | `SELECT … FOR UPDATE` |

Both locking queries **order rows by inventory item id**. Locking several rows in
one transaction deadlocks if two transactions take them in different orders; a
single stable ordering means everyone queues the same way. That is what makes
"two orders, one unit" resolve deterministically to exactly one winner rather
than "probably one".

Reservations carry an `expiresAt` (`fulfillflow.reservation.ttl`, default 30
minutes). Sweeping lapsed holds is Sprint 17.

## Database

Every schema change is a new Flyway migration under
`src/main/resources/db/migration` — existing migration files are never edited.
