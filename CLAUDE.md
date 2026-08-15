# CLAUDE.md

This file holds the standing rules Claude Code follows in this repo. The source
plan lives in `ROADMAP.md` — this file isn't a summary of it, it's **how to work**
against it.

## Skills

This repo has two project skills — call them instead of re-explaining the same
procedure every session:

* `/sprint-start` — starts the next sprint, enforces Rule 9 against
  `PROGRESS.md`, creates the branch, drafts a plan.
* `/sprint-done` — runs `mvn clean verify` + spotless, walks the Definition of
  Done, updates `PROGRESS.md`. Asks for approval before merging.

## Read first

At the start of every session:

1. Read the "Current status and next step" section at the end of `ROADMAP.md`.
2. Read `PROGRESS.md` — which sprint's items are checked, which aren't.
3. If the current sprint has any unchecked Acceptance Criteria, **finish those
   first.** Don't start a new sprint's code. This rule is non-negotiable (see
   ROADMAP.md Section 4, Rule 9).
4. Before starting a sprint, read that sprint's full section in `ROADMAP.md` —
   entities, flow, technical topics, acceptance criteria.

## Module boundaries

* A module **never** accesses another module's repository directly.
  Cross-module communication goes through a public application service, a
  domain event, or an integration event.
* No business logic in controllers — request/response mapping and an
  application service call only.
* Entities are never returned directly as API responses — always through a
  DTO/response class.
* Every database change is a Flyway migration file. No hand-run SQL.

## AI / LLM rules (Sprint 5 and any AI feature after it)

* An LLM call is **never the required path.** The heuristic/deterministic layer
  runs first and produces a meaningful result on its own.
* `LLM_ENABLED=false` must let the **entire test suite pass without an API key.**
  This repeats the same rule from the Invoice Parser project — CI must not
  require a paid API key.
* LLM calls carry a hard timeout and a max input size.
* The Claude client lives under `shared/ai` behind an interface — no module
  imports the Anthropic SDK directly.
* An LLM's recommendation (if any) is never applied automatically; it always
  goes through a review/approval step.

## Testing discipline

* Critical business rules → unit test.
* Critical workflows (concurrency, reservation, idempotency, event flow) →
  integration test with Testcontainers.
* A sprint isn't "done" without its tests written.
* Nothing gets merged if `mvn clean verify` fails.

## Git workflow

* Each sprint on its own branch: `feature/sprint-NN-short-name`
* Commit messages follow Conventional Commits: `feat:`, `fix:`, `test:`,
  `refactor:`, `docs:`
* When a sprint ends: tests pass → `mvn spotless:apply` → README/PROGRESS.md
  updated → squash-merged into `main`.
* **Claude Code always asks for approval before merging into `main`** — it
  never merges automatically.

## Definition of Done (summary of ROADMAP.md Section 9)

A sprint isn't done until **all** of these hold:

- [ ] The feature works
- [ ] Validation + error handling are in place
- [ ] Unit tests are written
- [ ] Required integration tests are written
- [ ] A Flyway migration exists
- [ ] Swagger docs are current
- [ ] README/PROGRESS.md are updated
- [ ] No open TODOs in the code
- [ ] `mvn clean verify` passes

## Commands

```bash
docker compose up -d          # local Postgres
mvn spotless:apply            # format
mvn clean verify              # build + all tests
mvn test -Dtest=ClassName     # a single test class
```

## Notes specific to Sprint 21 (cloud infra)

* Terraform state lives in S3, never committed locally.
* No secrets in the Ansible inventory — use SSM Parameter Store or env vars.
* `terraform destroy` is always kept working (cost control — tear the
  infrastructure down once the demo is over).
