# FulfillFlow — Project Roadmap

## 1. Project purpose

FulfillFlow is a backend-heavy e-commerce fulfillment platform that manages
orders, inventory reservation, payment, shipping, returns, product inspection,
and refunds.

The project must demonstrate:

* Production-grade backend development with Java and Spring Boot
* Domain-driven, modular architecture
* PostgreSQL and transaction management
* Concurrency and stock consistency
* Event-driven architecture
* Kafka
* Idempotency
* Transactional outbox
* Retry and dead-letter handling
* Integration testing with Testcontainers
* Authentication and authorization
* Observability
* AI-assisted decision making (heuristic-first, LLM-fallback)
* Docker and CI/CD
* Infrastructure as Code deployed to a real cloud environment
* A simple but professional operations dashboard

---

# 2. Fixed technology choices

## Backend

* Java 21
* Spring Boot 4.1
* Maven
* Spring Web MVC
* Spring Data JPA
* Hibernate
* Spring Validation
* Spring Security
* Spring Modulith

## Database and messaging

* PostgreSQL
* Flyway
* Redis
* Apache Kafka

## AI / LLM

* Anthropic Claude API (official Anthropic Java SDK, or a direct REST call)
* Heuristic-first: the LLM is only called for ambiguous cases
* `LLM_ENABLED=false` must let the entire test suite pass without an API key —
  this rule is non-negotiable, including in CI

## Deviation from this plan (recorded during implementation)

This section lists Java 21. The project actually builds on **Java 25** with
Spring Boot 4.1 — Fedora 44 doesn't package a Java 21 JDK, and Java 25 is also
an LTS release fully supported by Spring Boot 4.1, so the target version was
switched during Sprint 0. Every other technology choice in this section is
unaffected.

## Testing

* JUnit 5
* Mockito
* AssertJ
* Testcontainers
* REST Assured
* Awaitility
* ArchUnit or Spring Modulith verification tests

## API and documentation

* OpenAPI 3
* Swagger UI
* Problem Details–based error model

## DevOps and observability

* Docker
* Docker Compose
* GitHub Actions
* Spring Boot Actuator
* Micrometer
* Prometheus
* Grafana
* OpenTelemetry
* JaCoCo
* Spotless

## Cloud and Infrastructure as Code

* AWS (VPC, EC2, S3)
* Terraform
* Ansible
* Kubernetes (k3s — real K8s experience without an EKS control-plane bill)
* Amazon ECR

## Frontend

* React
* TypeScript
* Vite
* TanStack Query
* React Router
* Material UI

---

# 3. Architectural decision

The first version is a modular monolith.

```text
com.ozanalpkaya.fulfillflow
├── auth
├── customer
├── catalog
├── inventory
├── order
├── payment
├── shipment
├── returnrequest
├── inspection
├── refund
├── notification
├── audit
└── shared
```

Each module owns its own:

* domain entities,
* repositories,
* application services,
* controllers,
* events.

A module never accesses another module's repository directly.

Cross-module communication happens through:

* a public application service,
* a domain event,
* or an integration event.

**AI integration note**: the Claude API client lives under `shared/ai`. The
`payment` module uses it for risk assessment in Sprint 5. If another module
(e.g. `inspection`) later needs the same client, it goes through `shared/ai`
rather than writing its own integration.

---

# 4. Scope rules

Throughout the project, we follow these rules:

1. We do not split into microservices from day one.
2. Every sprint ends with working, tested code.
3. Business rules come before infrastructure.
4. Controllers never contain business logic.
5. Entities are never returned directly as API responses.
6. Every database change goes through a Flyway migration.
7. Critical business rules are protected by unit tests.
8. Critical workflows are verified by integration tests.
9. The next sprint's code does not start until the current sprint is complete.
10. Unnecessary features go to a backlog, not into the main plan.
11. An LLM call is never the required path — the heuristic layer always
    produces a meaningful result on its own, and the system keeps working even
    without the LLM.

---

# Sprint 0 — Project Foundation

## Goal

Set up the project's foundation and development environment.

## Tasks

* Create the GitHub repository
* Scaffold the Spring Boot project
* Configure Java 21 and Maven
* Set up the package structure
* PostgreSQL Docker Compose service
* Connect the application to PostgreSQL
* Set up Flyway
* First migration file
* Global exception handling
* Standard API error model
* Actuator health endpoint
* Spotless configuration
* Basic README

## Initial package structure

```text
src/main/java/com/ozanalpkaya/fulfillflow
├── FulfillFlowApplication.java
├── shared
│   ├── exception
│   ├── api
│   └── config
└── order
```

## Acceptance criteria

* The application runs successfully.
* PostgreSQL comes up via container.
* Flyway migrations run automatically.
* `/actuator/health` returns a successful response.
* Errors return in a standard JSON format.
* The GitHub repository builds cleanly.

## Portfolio output

A working project foundation and a professional repository starting point.

**Status: Done**

---

# Sprint 1 — Customer and Product Catalog

## Goal

Build the customer and product catalog domains.

## Customer features

* Create a customer
* View a customer
* Update a customer
* Customer active/inactive status
* Email uniqueness check

## Product features

* Create a product
* View a product
* Update a product
* SKU uniqueness
* Product active/inactive status
* Price info
* Currency

## Core entities

```text
Customer
Product
```

## Example fields

```text
Customer
- id
- firstName
- lastName
- email
- status
- createdAt
- updatedAt
```

```text
Product
- id
- sku
- name
- description
- price
- currency
- status
- createdAt
- updatedAt
```

## Technical work

* Request and response DTOs
* Bean Validation
* Mapper layer
* Pagination
* Filtering
* Global error handling
* Repository integration tests
* Controller API tests

## Acceptance criteria

* Duplicate emails are rejected.
* Duplicate SKUs are rejected.
* Invalid requests return understandable errors.
* Pagination works.
* Product and Customer entities are never returned directly from the API.
* PostgreSQL Testcontainer tests pass.

**Status: Done**

---

# Sprint 2 — Warehouse and Inventory

## Goal

Build warehouse and stock management.

## Features

* Create a warehouse
* Add a product to a warehouse
* Increase stock
* Decrease stock
* Query available stock
* Record stock movements

## Entities

```text
Warehouse
InventoryItem
InventoryMovement
```

## InventoryItem fields

```text
- id
- warehouseId
- productId
- availableQuantity
- reservedQuantity
- version
```

## InventoryMovement types

```text
STOCK_IN
STOCK_OUT
RESERVATION
RESERVATION_RELEASE
ADJUSTMENT
RETURN
```

## Technical topics

* Optimistic locking
* `@Version`
* Transaction management
* Database constraints
* Unique warehouse-product relationship
* Stock movement audit trail

## Acceptance criteria

* Stock can never go below zero.
* A duplicate inventory record for the same product and warehouse can't be opened.
* Every stock change produces a movement record.
* A concurrent update scenario is tested.
* An optimistic locking failure is handled correctly.

## Portfolio value

This sprint moves past plain CRUD and demonstrates concurrency and data
consistency.

## Deviation from this plan (recorded during implementation)

`InventoryItem` above lists `productId`. It was implemented as
**`productVariantId`**: the SKU lives on `ProductVariant` in this codebase, so
the variant — not the product — is the stockable unit. The unique constraint is
`(warehouse_id, product_variant_id)`.

Consequence for later sprints: **order lines reference a product variant, not
a product**, and so does the Sprint 4 reservation flow. When Sprint 3 and
Sprint 4 are implemented, their `OrderItem` and `InventoryReservation` entities
should key on `productVariantId` to stay consistent with this table, not on a
bare `productId`.

**Status: Done**

---

# Sprint 3 — Order Creation

> **Consistency note (from the Sprint 2 deviation):** `OrderItem` references a
> **product variant**, not a bare product — key it on `productVariantId` to
> match `InventoryItem` and `ProductVariant`.

## Goal

Build order creation and the foundation of the order lifecycle.

## Entities

```text
Order
OrderItem
```

## Order statuses

```text
CREATED
INVENTORY_RESERVED
CONFIRMED
CANCELLED
PAYMENT_FAILED
SHIPPED
DELIVERED
```

## Features

* Create an order for a customer
* Add products to an order
* Snapshot the product price at order time
* Compute the order total
* View an order
* List a customer's orders
* Valid status transition checks

## Rules

* An inactive customer cannot create an order.
* An inactive product cannot be added to an order.
* Quantity must be greater than zero.
* The order total is computed server-side.
* The total sent by the client is never trusted.
* Once an order is created, its order item prices never change.

## Acceptance criteria

* The order total is computed correctly.
* Invalid products and customers are rejected.
* Invalid status transitions are rejected.
* Order creation is verified by an integration test.
* Order detail returns the item snapshot info.

---

# Sprint 4 — Inventory Reservation Workflow

> **Consistency note (from the Sprint 2 deviation):** reservation operates on
> `productVariantId`, matching `InventoryItem` and the `OrderItem` from Sprint 3.

## Goal

Reserve inventory when an order is created.

## New entity

```text
InventoryReservation
```

## Reservation statuses

```text
ACTIVE
CONFIRMED
RELEASED
EXPIRED
```

## Flow

```text
Order Created
    ↓
Inventory Reservation Requested
    ↓
Stock Available?
    ├── Yes → Inventory Reserved
    └── No  → Order Cancelled
```

## Features

* Reserve stock for order items
* Decrease `availableQuantity`
* Increase `reservedQuantity`
* Rollback on reservation failure
* Release the reservation when an order is cancelled
* Reservation expiration time

## Technical topics

* Reserving multiple items in a single transaction
* Preventing partial reservation
* Pessimistic vs. optimistic locking comparison
* Concurrency integration tests

## Critical test scenario

Two orders placed at the same time when only one unit of stock exists.

Expected result:

* Only one order succeeds.
* The other order fails due to insufficient stock.
* Stock never goes negative.

## Acceptance criteria

* No overselling occurs.
* No partial reservation occurs.
* Stock is released when an order is cancelled.
* The concurrent reservation test passes.

---

# Sprint 5 — Payment Simulation

## Goal

Build a payment module that simulates a real payment provider **and add a risk
assessment layer built on a heuristic-first, LLM-fallback architecture.**

## Entity

```text
Payment
RiskAssessment
```

## Payment statuses

```text
PENDING
AUTHORIZED
CAPTURED
FAILED
CANCELLED
REFUNDED
PARTIALLY_REFUNDED
```

## Features

* Initiate payment for an order
* Payment authorization simulation
* Successful payment
* Failed payment
* Payment reference
* Payment attempt record
* Duplicate payment prevention
* **Risk assessment (new)**

## Flow

```text
Inventory Reserved
    ↓
Risk Assessment
    ├── Deterministic rules → Risk Score (0.0–1.0)
    │
    ├── Low score  (< LOW_THRESHOLD)      → Auto-approve, LLM is never called
    ├── Mid score (ambiguous band)        → Sent to Claude for an explanation + recommendation
    └── High score (>= HIGH_THRESHOLD)    → Auto-decline, LLM is never called
    ↓
Payment Authorization
    ├── Success → Order Confirmed
    └── Failure → Reservation Released
                  Order Cancelled
```

## Risk Assessment — deterministic rules (heuristic layer)

```text
- Order amount above a threshold
- How many orders from the same customer in a short window (velocity check)
- Billing/shipping country mismatch
- Number of consecutive failed attempts with the same payment method
- New customer + high amount combination
```

Each rule contributes a weighted score to the total. The score and which rules
fired are stored in the `RiskAssessment` table — this record is created even
when the LLM is never called, so the heuristic layer works and is tested fully
independently of the LLM.

## Risk Assessment — LLM fallback layer

When the score falls in the mid band (e.g. 0.4–0.7), the triggered rules plus
order context are sent to Claude; the response is a plain-text risk explanation
plus an `APPROVE / HOLD / DECLINE` recommendation. This recommendation is never
applied automatically — the payment moves to `PENDING_REVIEW`, and a support
agent (the role defined in Sprint 15) approves or rejects it.

## Technical topics

* Payment provider abstraction
* Fake payment provider implementation
* Strategy pattern
* Simulated external integration failures
* Timeout simulation
* Retry-friendly design
* Claude client wrapper under `shared/ai`, behind an interface, so the provider
  can be swapped
* Hard timeout and max input token limit on LLM calls
* Risk assessment works fully in heuristic-only mode with `LLM_ENABLED=false`

## Acceptance criteria

* The same order can't be paid twice.
* A failed payment releases the inventory reservation.
* A successful payment moves the order to confirmed.
* The payment provider is abstracted away from the application service.
* The heuristic risk score is computed correctly and tested without the LLM.
* The LLM is only called for mid-band scores — never for the low or high band
  (verified with a mock).
* The entire test suite passes without an API key when `LLM_ENABLED=false`.
* The LLM's recommendation never auto-approves or auto-declines a payment — it
  always lands in review.

---

# Sprint 6 — Idempotency

## Goal

Handle duplicate HTTP requests safely.

## Where it applies

* Order creation
* Payment creation
* Refund creation

## HTTP example

```http
POST /api/v1/orders
Idempotency-Key: e37c7740-...
```

## New entity

```text
IdempotencyRecord
```

## Stored fields

```text
- idempotencyKey
- requestHash
- operation
- responseStatus
- responseBody
- createdAt
- expiresAt
```

## Rules

* Resending the same key with the same request returns the previous response.
* The same key with a different request body returns an error.
* The same payment is never processed twice.
* The same order is never created twice.

## Acceptance criteria

* A duplicate order request creates a single order.
* A duplicate payment request creates a single payment.
* A request-hash mismatch returns an error.
* A concurrent duplicate-request scenario is tested.

---

# Sprint 7 — Internal Domain Events

## Goal

Reduce direct coupling between modules.

## Events

```text
OrderCreatedEvent
InventoryReservedEvent
InventoryReservationFailedEvent
PaymentAuthorizedEvent
PaymentFailedEvent
OrderConfirmedEvent
OrderCancelledEvent
```

## Tasks

* Spring Application Events
* `@TransactionalEventListener`
* Event listeners separated per module
* Event payloads are immutable
* An event naming standard
* Event timestamp and aggregate ID info

## Flow

```text
Order module
    publishes OrderCreatedEvent

Inventory module
    consumes OrderCreatedEvent
    publishes InventoryReservedEvent

Payment module
    consumes InventoryReservedEvent
    publishes PaymentAuthorizedEvent
```

## Acceptance criteria

* The Order module doesn't use InventoryRepository.
* The Inventory module doesn't use PaymentRepository.
* Module-boundary tests pass.
* The event workflow is verified by an integration test.

---

# Sprint 8 — Transactional Outbox

## Goal

Guarantee reliability between a database transaction and publishing its event.

## New entity

```text
OutboxEvent
```

## Fields

```text
- id
- aggregateType
- aggregateId
- eventType
- payload
- status
- createdAt
- publishedAt
- retryCount
```

## Outbox statuses

```text
PENDING
PROCESSING
PUBLISHED
FAILED
```

## Features

* Outbox record written in the same transaction as the domain event
* Background publisher
* Retry
* Failed-event record
* JSON payload
* Duplicate-publish protection

## Technical topics

* Scheduled polling
* Row locking
* Batch processing
* Retry count
* Backoff
* Event serialization

## Acceptance criteria

* No outbox record is created if the business transaction rolls back.
* No event is lost if the business transaction succeeds.
* A publisher failure retries the event.
* The system stays consistent if the same event is processed twice.

---

# Sprint 9 — Kafka Integration

## Goal

Publish outbox events through Kafka.

## Kafka topics

```text
fulfillflow.orders
fulfillflow.inventory
fulfillflow.payments
fulfillflow.shipments
fulfillflow.returns
fulfillflow.refunds
```

## Features

* Kafka producer
* Kafka consumer
* Aggregate ID as the event key
* Event headers
* Event versioning
* Consumer groups
* JSON serialization
* Kafka Testcontainer

## Sample integration event

```text
OrderConfirmedIntegrationEvent
- eventId
- eventVersion
- orderId
- customerId
- totalAmount
- currency
- occurredAt
```

## Acceptance criteria

* An outbox event is sent to Kafka.
* The Kafka message goes to the correct topic.
* The consumer can process the message.
* No event is lost when Kafka is unavailable.
* Kafka integration tests run against a real container.

---

# Sprint 10 — Reliable Consumers, Retry and DLQ

## Goal

Bring Kafka consumers up to production quality.

## New entity

```text
ProcessedMessage
```

## Features

* Idempotent consumer
* Duplicate-message check
* Retry topic
* Dead-letter topic
* Distinguishing transient vs. permanent errors
* Consumer error logging
* Manual replay endpoint or admin action

## Sample topics

```text
fulfillflow.shipments
fulfillflow.shipments.retry
fulfillflow.shipments.dlq
```

## Acceptance criteria

* The same Kafka message processed twice still produces a single shipment.
* Transient errors are retried.
* Permanent errors go to the DLQ.
* Events in the DLQ are observable.
* The consumer resumes safely after a restart.

---

# Sprint 11 — Shipment

## Goal

Build the shipping process for confirmed orders.

## Entity

```text
Shipment
ShipmentEvent
```

## Shipment statuses

```text
PENDING
READY
SHIPPED
IN_TRANSIT
DELIVERED
FAILED
RETURNED
```

## Features

* Create a shipment for a confirmed order
* Generate a tracking number
* Update shipment status
* A delivery event
* Shipment history
* Shipment provider abstraction
* Fake shipment provider

## Acceptance criteria

* A shipment can't be created for an order that isn't confirmed.
* No duplicate shipment is created for the same order.
* Status transition rules are enforced.
* A delivered event updates the order status.

---

# Sprint 12 — Returns

## Goal

Build the customer return-request process.

## Entities

```text
ReturnRequest
ReturnItem
```

## Return statuses

```text
REQUESTED
APPROVED
REJECTED
IN_TRANSIT
RECEIVED
INSPECTION_PENDING
COMPLETED
CANCELLED
```

## Features

* A return request for a delivered order
* Return reason
* Return item quantity
* Return-window check
* Approve and reject a return
* Return shipment reference
* The product arriving back at the warehouse

## Rules

* An order that hasn't been delivered can't be returned.
* No more than the ordered quantity can be returned.
* An item that's already been fully returned can't be returned again.
* A request can't be created once the return window has passed.

## Acceptance criteria

* Partial returns are supported.
* Duplicate returns are rejected.
* Return quantity is validated.
* The return workflow is verified by an integration test.

---

# Sprint 13 — Product Inspection and Grading

## Goal

Build the quality-control process for returned products.

## Entity

```text
Inspection
```

## Grade values

```text
GRADE_A
GRADE_B
GRADE_C
REPAIR_REQUIRED
SCRAP
```

## Disposition values

```text
RESTOCK
RESTOCK_DISCOUNTED
SEND_TO_REPAIR
DISCARD
```

## Features

* Inspection queue
* Inspector assignment
* Condition notes
* Grade assignment
* Photo URL fields
* Inspection result
* Stock action

## Flow

```text
Return Received
    ↓
Inspection
    ├── Grade A → Normal Stock
    ├── Grade B → Discounted Stock
    ├── Repair  → Repair Queue
    └── Scrap   → Discard
```

## Acceptance criteria

* Inspection can only happen for a received return.
* An inspection result produces an inventory movement.
* The same return item can't be inspected twice.
* Grade and disposition rules are validated.

## Portfolio value

This sprint is what sets FulfillFlow apart from a standard order app.

---

# Sprint 14 — Refund

## Goal

Create a refund based on the return and inspection result.

## Entity

```text
Refund
```

## Refund statuses

```text
PENDING
PROCESSING
COMPLETED
FAILED
```

## Features

* Full refund
* Partial refund
* Refund amount calculation
* Link to the payment reference
* Duplicate refund prevention
* Refund provider abstraction
* Failed refund retry

## Rules

* Total refunds can't exceed the payment amount.
* No duplicate refund for the same return item.
* The refund amount is computed server-side.
* The amount sent by the client is never trusted.

## Acceptance criteria

* Partial refunds are computed correctly.
* Duplicate refunds are rejected.
* A failed refund can be retried.
* Payment status is updated correctly.

---

# Sprint 15 — Authentication and Authorization

## Goal

Secure the system with role-based access.

## Roles

```text
CUSTOMER
WAREHOUSE_OPERATOR
INSPECTOR
SUPPORT_AGENT
ADMIN
```

## Features

* JWT authentication
* Login
* Password hashing
* Role-based access control
* Method-level security
* Customer data ownership
* Audit user info

## Permissions

### CUSTOMER

* Views their own orders.
* Creates their own return requests.

### WAREHOUSE_OPERATOR

* Creates stock movements.
* Handles return-received processing.

### INSPECTOR

* Creates inspections.
* Enters inspection results.

### SUPPORT_AGENT

* Views orders and returns.
* Performs certain operational actions.

### ADMIN

* Has access to everything.

## Acceptance criteria

* A customer can't see another customer's order.
* An inspector can't adjust stock.
* A warehouse operator can't initiate a refund.
* Unauthorized access returns 401 or 403.

---

# Sprint 16 — Audit Trail

## Goal

Make critical operations auditable.

## Entity

```text
AuditLog
```

## Recorded fields

```text
- actorId
- actorRole
- action
- resourceType
- resourceId
- previousValue
- newValue
- timestamp
- correlationId
```

## Audit scope

* Order status changes
* Inventory adjustments
* Return approve/reject
* Inspection results
* Refund operations
* Role changes

## Acceptance criteria

* Critical operations produce an audit record.
* Audit records can't be modified after the fact.
* A per-resource audit timeline can be viewed.
* An operation chain can be traced via correlation ID.

---

# Sprint 17 — Redis and Reservation Expiration

## Goal

Manage temporary and distributed data with Redis.

## Where Redis is used

* Reservation expiration
* Idempotency cache
* Rate limiting
* Product cache
* Distributed coordination, where needed

## Features

* Release expired reservations
* Reservation TTL
* An expired-reservation event
* Cache invalidation
* Redis Testcontainer

## Acceptance criteria

* An unpaid reservation is released automatically.
* Its stock becomes available again.
* The cache never returns stale data.
* The system fails in a controlled way when Redis is unavailable.

---

# Sprint 18 — API Documentation and Developer Experience

## Goal

Make it easy for another developer to run the project.

## Tasks

* OpenAPI
* Swagger UI
* Sample API requests
* A Postman or Bruno collection
* Local setup documentation
* Architecture diagram
* Module diagram
* Sequence diagram
* Event catalog
* Error catalog
* Sample environment variables
* Seed data

## README sections

```text
Project Overview
Architecture
Technology Stack
Local Setup
Running Tests
API Documentation
Main Workflows
Event Flow
Design Decisions
Trade-offs
Future Improvements
```

## Acceptance criteria

* A new developer can run the project from the README alone.
* The core workflow can be tried through Swagger.
* Architectural decisions are documented.
* The purpose and payload shape of every event is explained.

---

# Sprint 19 — Observability

## Goal

Observe the system's behavior through metrics, logs, and traces.

## Features

* Structured JSON logs
* Correlation ID
* Request logging
* Micrometer metrics
* Prometheus
* Grafana
* OpenTelemetry
* Distributed tracing
* Custom business metrics

## Metrics

```text
orders_created_total
orders_cancelled_total
inventory_reservation_failures_total
payments_failed_total
returns_requested_total
refunds_failed_total
outbox_pending_events
kafka_consumer_failures_total
```

## Dashboards

* Order workflow dashboard
* Inventory failures
* Payment success/failure
* Kafka consumer health
* JVM metrics
* Database connection pool

## Acceptance criteria

* A single order's entire processing chain can be traced by correlation ID.
* Prometheus can scrape the metrics.
* The Grafana dashboard works.
* The outbox backlog is observable.
* The DLQ message count is visible.

---

# Sprint 20 — CI/CD and Quality Gates

## Goal

Enforce automatic quality checks on every commit and pull request.

## GitHub Actions pipeline

```text
Checkout
Setup Java 21
Maven Compile
Formatting Check
Unit Tests
Integration Tests
Architecture Tests
JaCoCo Report
Docker Image Build
Dependency Scan
```

## Additional features

* Branch protection
* Pull request template
* Issue template
* Conventional commits
* Automated release tag
* Docker image publication

## Acceptance criteria

* A failing test fails the pipeline.
* A formatting error blocks the merge.
* Integration tests run in the CI environment.
* The Docker image is built automatically.
* A coverage report is produced.

---

# Sprint 21 — Cloud Infrastructure and Kubernetes Deployment (NEW)

## Goal

Move the project past Docker Compose and run it in a real cloud environment, on
infrastructure defined as code.

## Tasks

* AWS infrastructure via Terraform: VPC, subnet, security group, one EC2
  instance, an S3 bucket for Terraform state
* EC2 bootstrap via Ansible: Docker, k3s, baseline security hardening
* Amazon ECR: the artifact registry the production Docker image is pushed to
* Kubernetes manifests (Deployment, Service, ConfigMap, Secret) on k3s
* Extend the Sprint 20 GitHub Actions pipeline: build → push to ECR →
  `kubectl apply` / `helm upgrade` on k3s
* Install Prometheus on the k3s cluster, scraping the Actuator's
  `/actuator/prometheus` endpoint
* Grafana dashboard — the Sprint 19 metrics, now visible on k3s too

## Technical topics

* Terraform module structure (network, compute, state)
* Ansible inventory and playbook structure
* Injecting env vars via Kubernetes Secrets (DB credentials, `ANTHROPIC_API_KEY`)
* Health-check–gated rollouts — a bad deploy must never take traffic
* Cost control: a single EC2 running k3s instead of EKS (no control-plane fee)

## Acceptance criteria

* `terraform apply` provisions the AWS infrastructure from scratch.
* The Ansible playbook gets the EC2 instance to a working k3s state with no
  manual steps.
* The CI/CD pipeline auto-deploys to ECR + k3s on a push to main.
* A bad deploy is caught by the health check and rolled back.
* Prometheus collects real metrics from the application running on k3s.
* `terraform destroy` cleanly tears the infrastructure down (cost control).

## Portfolio value

This sprint turns the project from "a demo that runs via Docker Compose" into
"a system running on real cloud infrastructure, managed as code" — this is
exactly what gets asked about most in DevOps-adjacent interviews.

---

# Sprint 22 — Operations Dashboard

## Goal

Build a minimal frontend that surfaces the backend workflows.

## Pages

```text
Login
Dashboard
Orders
Order details
Inventory
Returns
Inspection queue
Failed events
Audit timeline
```

## Dashboard metrics

* Daily order count
* Failed payment count
* Low-stock products
* Pending returns
* Pending inspections
* DLQ event count

## Order timeline

```text
Order Created
Inventory Reserved
Payment Authorized
Order Confirmed
Shipment Created
Delivered
Return Requested
Refund Completed
```

## Acceptance criteria

* Real data is shown via the backend APIs.
* Menus change based on role.
* Loading, error, and empty states exist.
* The frontend doesn't shift the project's focus away from the backend.

---

# Sprint 23 — Deployment and Final Portfolio Preparation

## Goal

Prepare the project for a working demo and portfolio presentation.

## Tasks

* Production Dockerfile
* A production-like Docker Compose setup
* Environment configuration
* Database migration strategy
* Demo seed data
* Demo users
* Screenshots
* Architecture visuals
* Demo video
* Cleaning up the GitHub repository
* CV and LinkedIn project description

## Demo scenario

```text
1. A customer is created.
2. Products and inventory are added.
3. An order is created.
4. Inventory is reserved.
5. Payment is authorized.
6. A shipment is created.
7. The order is marked delivered.
8. A return request is created.
9. An inspection is performed.
10. A refund is completed.
11. The audit timeline and event flow are shown.
12. The AI risk assessment engaging on a mid-band order is shown.
13. The Terraform-provisioned cloud infrastructure and the k3s deployment are shown.
```

## Acceptance criteria

* The project runs with a single command.
* The demo workflow can be completed start to finish.
* No unnecessary or half-finished code remains in the repository.
* The README is in professional shape.
* A short demo video of the project exists.
* Measurable technical bullet points for the CV are ready.

---

# 5. Sprint groups

## Phase 1 — Core Backend

```text
Sprint 0–6
```

Delivers:

* Customer
* Product
* Inventory
* Order
* Reservation
* Payment (including risk assessment)
* Idempotency

At the end of this phase, the project is already portfolio-worthy on its own.

## Phase 2 — Event-Driven Architecture

```text
Sprint 7–10
```

Delivers:

* Domain events
* Transactional outbox
* Kafka
* Retry
* DLQ
* Idempotent consumer

This phase is one of the highest-value stretches for Java backend interviews.

## Phase 3 — Fulfillment and Returns

```text
Sprint 11–14
```

Delivers:

* Shipment
* Returns
* Inspection
* Refund

This phase is what separates the project from a standard e-commerce CRUD app.

## Phase 4 — Production Readiness

```text
Sprint 15–21
```

Delivers:

* Security
* Audit
* Redis
* API documentation
* Observability
* CI/CD
* Cloud infrastructure (Terraform + Ansible + K8s)

## Phase 5 — Presentation

```text
Sprint 22–23
```

Delivers:

* Operations dashboard
* Deployment
* Demo
* Portfolio preparation

---

# 6. MVP boundary

The minimum portfolio version spans Sprint 0–10.

Once the MVP is complete, the system must be able to:

```text
Create Customer
Create Product
Add Inventory
Create Order
Reserve Inventory
Process Payment
Score-based fraud risk assessment (heuristic + LLM fallback)
Confirm or Cancel Order
Prevent Duplicate Requests
Publish Events Through Outbox
Send Events to Kafka
Retry Failed Consumers
Move Permanent Failures to DLQ
```

Sprint 11 onward makes the project stronger and more distinctive; Sprint 21
takes it from "a backend demo" to "a system actually running on real cloud
infrastructure."

---

# 7. Estimated pace

For each sprint, the target is:

* One main domain topic
* 1–3 days of development
* The last day for tests, refactoring, and documentation

Aggressive pace:

```text
Phase 1: 2–3 weeks
Phase 2: 1–2 weeks
Phase 3: 1–2 weeks
Phase 4: 2–3 weeks (+3-5 days for the new Sprint 21)
Phase 5: 3–5 days
```

Total:

```text
Aggressive pace: 7–9 weeks
Balanced pace: 10–13 weeks
```

Target the MVP level within the first 3–4 weeks.

---

# 8. Git workflow

A separate branch per sprint:

```text
feature/sprint-01-customer-catalog
feature/sprint-02-inventory
feature/sprint-03-order-creation
```

Example commits:

```text
feat: add customer registration
feat: implement inventory reservation
test: cover concurrent stock reservation
refactor: extract payment provider interface
docs: document order workflow
```

At the end of every sprint:

1. Run all tests.
2. Format the code.
3. Update the README.
4. Complete the sprint checklist.
5. Squash-merge the branch into `main`.
6. Move to the next sprint.

---

# 9. Definition of Done

A sprint counts as done only when all of the following hold:

* The feature works.
* Validation is complete.
* Error handling is complete.
* Unit tests are written.
* Required integration tests are written.
* A Flyway migration is ready.
* Swagger documentation is current.
* The README or technical doc is updated.
* No open TODOs remain in the code.
* `mvn clean verify` passes.
* The code is merged into `main`.

---

# 10. Current status and next step

```text
Sprint 0  Done
Sprint 1  Done
Sprint 2  Done
Sprint 3  Done
Sprint 4  Done
Sprint 5  Done
Sprint 6+ Not started
```

Per Rule 9 ("the next sprint's code does not start until the current sprint is
complete"), the next step is **Sprint 6 — Idempotency.**

`PROGRESS.md` carries the per-sprint checklists and the implementation notes;
this block is only the high-level position.

Deviations from this plan recorded during implementation, which apply going
forward:

* Section 2 — Java version.
* Sprint 2 — stock is tracked per `productVariantId`, not `productId`, because
  the SKU lives on the variant. Order lines reference a variant for the same
  reason.
* Sprint 5 — `PaymentStatus.PENDING_REVIEW` was added to the status list (the
  LLM section of that sprint requires it), and a failed payment moves the order
  through `PAYMENT_FAILED` and then `CANCELLED` rather than straight to one of
  them.