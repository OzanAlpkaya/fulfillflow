# FulfillFlow — Progress

Source plan: `ROADMAP.md`. This file is updated at the end of every sprint.

- [x] **Sprint 0** — Project Foundation
- [x] **Sprint 1** — Customer and Product Catalog
- [x] **Sprint 2** — Warehouse and Inventory
  - [x] Warehouse entity + repository + controller
  - [x] InventoryItem entity (availableQuantity, reservedQuantity, `@Version`)
  - [x] InventoryMovement entity (STOCK_IN / STOCK_OUT / RESERVATION / RESERVATION_RELEASE / ADJUSTMENT / RETURN)
  - [x] Stock increase/decrease endpoints
  - [x] Unique warehouse-product constraint — tracked per **product variant**, see note below
  - [x] Concurrent update integration test (two simultaneous stock updates)
  - [x] Optimistic locking error handling
- [ ] **Sprint 3** — Order Creation
- [ ] **Sprint 4** — Inventory Reservation Workflow
- [ ] **Sprint 5** — Payment Simulation + AI Risk Assessment
- [ ] **Sprint 6** — Idempotency
- [ ] **Sprint 7** — Internal Domain Events
- [ ] **Sprint 8** — Transactional Outbox
- [ ] **Sprint 9** — Kafka Integration
- [ ] **Sprint 10** — Reliable Consumers, Retry and DLQ

  **↑ MVP boundary (Sprint 0–10) ends here ↑**

- [ ] **Sprint 11** — Shipment
- [ ] **Sprint 12** — Returns
- [ ] **Sprint 13** — Product Inspection and Grading
- [ ] **Sprint 14** — Refund
- [ ] **Sprint 15** — Authentication and Authorization
- [ ] **Sprint 16** — Audit Trail
- [ ] **Sprint 17** — Redis and Reservation Expiration
- [ ] **Sprint 18** — API Documentation and Developer Experience
- [ ] **Sprint 19** — Observability
- [ ] **Sprint 20** — CI/CD and Quality Gates
- [ ] **Sprint 21** — Cloud Infrastructure and Kubernetes Deployment (new)
- [ ] **Sprint 22** — Operations Dashboard
- [ ] **Sprint 23** — Deployment and Final Portfolio Preparation

---

**Sprint 2 is complete.** Next up: **Sprint 3 — Order Creation** (read that
section in ROADMAP.md first).

Notes carried out of Sprint 2:

* **Stock is tracked per product variant, not per product.** ROADMAP lists
  `InventoryItem.productId`, but the SKU lives on `ProductVariant` in this
  codebase, so the column is `product_variant_id` and the unique constraint is
  `(warehouse_id, product_variant_id)`. Order lines in Sprint 3 should therefore
  reference a **variant**.
* `reservedQuantity` exists on `InventoryItem` and the `RESERVATION`,
  `RESERVATION_RELEASE` and `RETURN` movement types are already defined, but
  nothing writes them yet — that is Sprint 4 (reservation) and Sprint 12
  (returns).
* Optimistic-lock conflicts are resolved by a bounded retry (5 attempts,
  jittered backoff) in `InventoryService`; only an exhausted budget surfaces as
  `409 Conflict`.
* Spotless was added to `pom.xml` in this sprint, limited to non-invasive rules.
  Wiring `spotless:check` into the build as a quality gate is Sprint 20's job.
* Swagger/OpenAPI is still not a dependency, so the "Swagger docs current"
  Definition-of-Done item is not yet applicable — Sprint 18 introduces it.
