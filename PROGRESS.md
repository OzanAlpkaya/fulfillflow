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
- [x] **Sprint 3** — Order Creation
  - [x] Order + OrderItem entities, order line keyed on `productVariantId`
  - [x] Full status set with valid-transition checks (CREATED / INVENTORY_RESERVED / CONFIRMED / CANCELLED / PAYMENT_FAILED / SHIPPED / DELIVERED)
  - [x] Create an order for a customer, inactive customer rejected
  - [x] Add products to an order (at creation, and to an order still in `CREATED`)
  - [x] Inactive product or variant rejected
  - [x] Price snapshot at order time, verified by integration test
  - [x] Order total computed server-side, client total never trusted
  - [x] View an order with its item snapshots; list a customer's orders (paged)
- [x] **Sprint 4** — Inventory Reservation Workflow
  - [x] `InventoryReservation` + items, statuses ACTIVE / CONFIRMED / RELEASED / EXPIRED
  - [x] Reserve stock for order items — decreases `availableQuantity`, increases `reservedQuantity`
  - [x] All-or-nothing: no partial reservation, verified by integration test
  - [x] Rollback on failure — a short reservation cancels the order and leaves stock untouched
  - [x] Release the reservation when an order is cancelled
  - [x] Reservation expiration time (`expiresAt`; the sweeper is Sprint 17)
  - [x] Pessimistic locking with stable lock ordering, compared against Sprint 2's optimistic approach
  - [x] Concurrency test: two orders, one unit — exactly one wins
- [x] **Sprint 5** — Payment Simulation + AI Risk Assessment
  - [x] `Payment` + `PaymentAttempt` entities, full status set with valid-transition checks
  - [x] `RiskAssessment` + fired-rule rows, written for every payment
  - [x] Initiate payment for an order, payment reference, attempt record
  - [x] Duplicate payment prevention — service check plus a partial unique index
  - [x] Payment provider abstraction + deterministic fake (strategy pattern)
  - [x] Simulated declines, provider errors and timeouts
  - [x] Successful payment confirms the order and consumes the held stock
  - [x] Failed payment releases the reservation and cancels the order
  - [x] Heuristic risk layer: all five ROADMAP rules, weighted, configurable
  - [x] Heuristic score computed correctly and tested with no LLM
  - [x] Claude client under `shared/ai` behind an interface, hard timeout + max input size
  - [x] LLM called only for mid-band scores — verified with a mock
  - [x] Whole suite passes with no API key (`fulfillflow.ai.enabled=false` by default)
  - [x] LLM recommendation never auto-applied — it always lands in review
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

**Sprint 5 is complete.** Next up: **Sprint 6 — Idempotency** (read that section
in ROADMAP.md first).

Notes carried out of Sprint 5:

* **Two deviations from ROADMAP's Sprint 5 section**, both forced by its own
  text. `PaymentStatus.PENDING_REVIEW` is not in the status list, but the LLM
  section requires a payment to move there; and the failure path uses *both*
  `PAYMENT_FAILED` and `CANCELLED` (in that order) because the flow diagram says
  "reservation released, order cancelled" while the status set also defines
  `PAYMENT_FAILED`. Going through both keeps the reason recorded and reuses
  Sprint 3's transition table unchanged.
* **`blocksFurtherPayment()` and the `uk_payments_one_open_per_order` index must
  stay in step.** The enum method is what the service checks; the partial index
  (`WHERE status NOT IN ('FAILED','CANCELLED')`) is what actually holds under
  concurrent requests. `PaymentStatusTest` pins the enum side — if a new status
  is added, both need updating together.
* **Order addresses are all nullable.** Sprint 3's rows have none, so the country
  mismatch rule only fires when both sides are known. `Order.create` now takes
  billing and shipping addresses; Sprint 11 gets a real shipping address out of
  this for free.
* **`OrderSummary` is the new order read model**, following `CustomerSummary` and
  `ProductVariantSummary`. It carries only the countries out of the addresses —
  no other module needs a customer's street. `CustomerSummary` gained
  `createdAt` for the new-customer rule.
* **The payment flow is deliberately not `@Transactional`.** Two provider calls
  happen in the middle of it, and `RiskAssessmentService.assess` may call a
  model — holding a database transaction across a third party's outage is how a
  slow dependency becomes a connection-pool outage. `PaymentStateWriter` is its
  own bean for the same proxy reason `OrderStateWriter` is.
* **Jackson 3 is the app's mapper** (`tools.jackson.databind`), not Jackson 2 —
  Boot 4 moved. Jackson 2 is on the classpath only because the Anthropic SDK
  pulls it in, and there is no `com.fasterxml.jackson.databind.ObjectMapper`
  bean to inject. Use `tools.jackson.*` in application code.
* **Country columns are `VARCHAR(2)`, not `CHAR(2)`.** Postgres reports `CHAR` as
  `bpchar` and Hibernate's schema validation rejects it; `CHAR` would also pad
  with spaces, which would break country equality.
* Sprint 4 left `ReservationService.confirmForOrder` unused — `PaymentService`
  now calls it on a successful capture, as that note anticipated.
* **Not done here, on purpose:** the review endpoint is unauthenticated (Sprint
  15 owns the support-agent role), `REFUNDED`/`PARTIALLY_REFUNDED` are defined
  but unreachable until Sprint 14, and there is still no Swagger dependency
  (Sprint 18).
* **Known gap for Sprint 7/8:** `settle` confirms the reservation and then
  transitions the order in two separate transactions. A crash between them would
  leave stock consumed with the order still `INVENTORY_RESERVED`. Domain events
  and the outbox are what fix this properly.

Notes carried out of Sprint 4:

* **Reservation uses pessimistic locking, unlike Sprint 2's stock edits.** A
  reservation spans every line of an order and must be all-or-nothing, so an
  optimistic conflict would force the whole transaction to be redone and
  contenders can livelock. `InventoryItemRepository.lockAllByProductVariantIds`
  and `lockAllByIds` both **order rows by id** — that stable ordering is what
  stops two multi-line reservations deadlocking, so keep using them rather than
  loading rows ad hoc.
* **`OrderStateWriter` exists because of Spring's proxy.** `reserveInventory`
  must commit a cancellation while the reservation's own transaction rolls back,
  so the two must be separate transactions. Calling a `@Transactional` method on
  `this` bypasses the proxy entirely and silently runs with no transaction —
  that bug was caught by the tests here. Same reason `InventoryStockUpdater` is
  its own bean.
* **A line is never split across warehouses.** Each order line is reserved from
  one warehouse that can cover it in full (the one with the most stock).
  Splitting means multi-warehouse shipments, which is Sprint 11.
* Reservations carry `expiresAt` and the `EXPIRED` status, and
  `ReservationService.findLapsed` finds ones that have run out — but **nothing
  sweeps them yet**. That is Sprint 17.
* `ReservationService.confirmForOrder` consumes held stock without returning it
  to the available pool; Sprint 5 should call it when a payment succeeds.

Notes carried out of Sprint 3:

* **Sprint 4 starts from `OrderStatus.CREATED`.** The transition table in
  `OrderStatus` already allows `CREATED → INVENTORY_RESERVED` and
  `INVENTORY_RESERVED → CANCELLED`; use `order.transitionTo(...)` rather than
  adding a second status mechanism. `Order` already carries `@Version`.
* An order refuses new lines once it leaves `CREATED`
  (`OrderNotModifiableException`), so reservation cannot change what was ordered.
* `ProductVariantSummary` now carries `price`, `currency`, `productStatus` and a
  derived `orderable` flag; `CustomerSummary` is the new customer read model.
  Other modules should use these rather than the entities.
* **Sprint 5 will need billing/shipping addresses.** Its risk heuristic includes a
  "billing/shipping country mismatch" rule, but Sprint 3's entity list is only
  `Order` and `OrderItem`, so no address columns were added. Sprint 5 needs a
  migration for them.
* Two rules were implemented that the plan does not state explicitly, both
  forced by "the order total is computed server-side": every line of an order
  must share one currency (`MixedCurrencyOrderException`), and the same variant
  cannot appear twice on one order (`DuplicateOrderLineException`, matching the
  Sprint 1 precedent for duplicate SKUs).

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
