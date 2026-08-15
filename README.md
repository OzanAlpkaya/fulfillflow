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

## Database

Every schema change is a new Flyway migration under
`src/main/resources/db/migration` — existing migration files are never edited.
