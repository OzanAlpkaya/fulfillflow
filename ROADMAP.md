# FulfillFlow — Project Roadmap (v2 — AI + Cloud added)

> This is the amended version of the original plan: an AI risk-assessment layer
> folded into Sprint 5, and a new cloud infrastructure sprint inserted after
> Sprint 20 (old Sprints 21-22 renumbered to 22-23). Unchanged sections match the
> original plan.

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
11. **An LLM call is never the required path — the heuristic layer always
    produces a meaningful result on its own, and the system keeps working even
    without the LLM.**

---

# Sprint 0 — Project Foundation

*(unchanged)*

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

## Acceptance criteria

* The application runs successfully.
* PostgreSQL comes up via container.
* Flyway migrations run automatically.
* `/actuator/health` returns a successful response.
* Errors return in a standard JSON format.
* The GitHub repository builds cleanly.

**Status: Done**

---

# Sprint 1 — Customer and Product Catalog

*(unchanged)*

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

*(unchanged)*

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

## Deviation from this plan (recorded during implementation)

`InventoryItem` above lists `productId`. It was implemented as
**`productVariantId`**: the SKU lives on `ProductVariant` in this codebase, so
the variant — not the product — is the stockable unit. The unique constraint is
`(warehouse_id, product_variant_id)`.

Consequence for later sprints: **order lines reference a product variant**, and
so does the Sprint 4 reservation flow.

**Status: Done**

---

# Sprint 3 — Order Creation

*(unchanged — see original plan)*

---

# Sprint 4 — Inventory Reservation Workflow

*(unchanged — see original plan)*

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
fired are stored in the `RiskAssessment` table — **this record is created even
when the LLM is never called**, so the heuristic layer works and is tested fully
independently of the LLM.

## Risk Assessment — LLM fallback layer

When the score falls in the mid band (e.g. 0.4–0.7), the triggered rules plus
order context are sent to Claude; the response is a plain-text risk explanation
plus an `APPROVE / HOLD / DECLINE` recommendation. This recommendation is
**never applied automatically** — the payment moves to `PENDING_REVIEW`, and a
support agent (the role defined in Sprint 15) approves or rejects it.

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
* **The heuristic risk score is computed correctly and tested without the LLM.**
* **The LLM is only called for mid-band scores — never for the low or high band
  (verified with a mock).**
* **The entire test suite passes without an API key when `LLM_ENABLED=false`.**
* **The LLM's recommendation never auto-approves or auto-declines a payment — it
  always lands in review.**

---

# Sprint 6 — Idempotency
*(unchanged — see original plan)*

# Sprint 7 — Internal Domain Events
*(unchanged — see original plan)*

# Sprint 8 — Transactional Outbox
*(unchanged — see original plan)*

# Sprint 9 — Kafka Integration
*(unchanged — see original plan)*

# Sprint 10 — Reliable Consumers, Retry and DLQ
*(unchanged — see original plan)*

# Sprint 11 — Shipment
*(unchanged — see original plan)*

# Sprint 12 — Returns
*(unchanged — see original plan)*

# Sprint 13 — Product Inspection and Grading
*(unchanged — see original plan)*

# Sprint 14 — Refund
*(unchanged — see original plan)*

# Sprint 15 — Authentication and Authorization
*(unchanged — see original plan)*

# Sprint 16 — Audit Trail
*(unchanged — see original plan)*

# Sprint 17 — Redis and Reservation Expiration
*(unchanged — see original plan)*

# Sprint 18 — API Documentation and Developer Experience
*(unchanged — see original plan)*

# Sprint 19 — Observability
*(unchanged — see original plan)*

# Sprint 20 — CI/CD and Quality Gates
*(unchanged — see original plan)*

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

# Sprint 22 — Operations Dashboard (formerly Sprint 21)

*(content unchanged, only the number shifted — see original plan)*

---

# Sprint 23 — Deployment and Final Portfolio Preparation (formerly Sprint 22)

*(content unchanged, only the number shifted — see original plan)*

Two steps were added to the demo scenario:

```text
12. Show the AI risk assessment engaging on a mid-band order.
13. Show the Terraform-provisioned cloud infrastructure and the k3s deployment.
```

---

# 5. Sprint groups

## Phase 1 — Core Backend
```text
Sprint 0–6
```
*(unchanged, now includes the Sprint 5 risk assessment)*

## Phase 2 — Event-Driven Architecture
```text
Sprint 7–10
```
*(unchanged)*

## Phase 3 — Fulfillment and Returns
```text
Sprint 11–14
```
*(unchanged)*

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
* **Cloud infrastructure (Terraform + Ansible + K8s)**

## Phase 5 — Presentation
```text
Sprint 22–23
```
*(unchanged apart from renumbering)*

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

Sprint 11 onward makes the project stronger and more distinctive; Sprint 21 takes
it from "a backend demo" to "a system actually running on real cloud
infrastructure."

---

# 7. Estimated pace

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

---

# 8. Git workflow

*(unchanged — see original plan; Sprint 21 branch name: `feature/sprint-21-cloud-infra`)*

---

# 9. Definition of Done

*(unchanged — see original plan)*

---

# 10. Current status and next step

```text
Sprint 0  Done
Sprint 1  Done
Sprint 2  Done
Sprint 3+ Not started
```

Per Rule 9 ("the next sprint's code does not start until the current sprint is
complete"), the next step is **Sprint 3 — Order Creation.**

Note that Section 2 lists Java 21; the project actually builds on **Java 25**
with Spring Boot 4.1.
