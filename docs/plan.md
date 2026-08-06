# Implementation Plan for KAN-97 & KAN-98 (My Todo App)

**Date:** 2026-08-06

## Executive Summary

- This plan covers two additive API enhancements for the existing Spring Boot Todo REST service: (1) due date + priority + search endpoint (KAN-97) and (2) tags + bulk operations (KAN-98).
- All changes are planned to be **backwards-compatible**: existing endpoints and payloads remain valid and keep their current behavior.
- Data model evolution is minimal: add nullable fields to `Todo` and optional tag storage; no changes to required fields.
- New functionality is introduced through **new endpoints** (e.g., `/api/todos/search`, `/api/todos/bulk/...`) to reduce regression risk.
- Filtering/sorting will be implemented using Spring Data JPA patterns already in use (repository/service/controller layering).
- Bulk operations will be implemented as transactional service methods with clear response payloads (counts + ids) and input validation.
- Testing emphasis: integration tests at the controller layer (Spring Boot test) to ensure persistence, filtering, sorting, and bulk operations work end-to-end with H2.
- Rollout strategy is low-risk: deploy as additive features; optionally guard new endpoints with configuration flags if needed.
- No UI work is included; repository appears to be API-only.

## Current State Summary

### Repo structure

Key paths observed (branch `main`):

- `src/main/java/com/sriram/my/ToDoApplication.java` — Spring Boot entrypoint
- `src/main/java/com/sriram/my/todo/app/`
  - `controller/TodoController.java`
  - `service/TodoService.java`
  - `repository/TodoRepository.java`
  - `model/Todo.java`
- `src/main/resources/application.properties` — H2 + app config
- `src/test/java/com/example/demo/ToDoApplicationTests.java` — minimal test scaffold
- `pom.xml` — Maven build
- `Dockerfile` — container build
- `README.md` — runtime + endpoints documentation

### Runtime/stack, frameworks, tooling (evidenced)

- Java 17 (`pom.xml`, `README.md`)
- Spring Boot 3.4.1 (`pom.xml`, `README.md`)
- Spring Web, Spring Data JPA (`pom.xml`)
- H2 in-memory database (`pom.xml`, `application.properties`, `README.md`)
- Maven wrapper (`mvnw`, `mvnw.cmd`)
- Testing: `spring-boot-starter-test` (JUnit/Spring Test) (`pom.xml`)

### Key domains/modules

- **Todo domain**: single entity `Todo` with fields `id`, `title`, `completed` (`src/main/java/com/sriram/my/todo/app/model/Todo.java`).
- **REST API**: `TodoController` provides CRUD-ish endpoints (`src/main/java/com/sriram/my/todo/app/controller/TodoController.java`).
- **Service layer**: simple orchestration to repository (`src/main/java/com/sriram/my/todo/app/service/TodoService.java`).
- **Repository**: `TodoRepository extends JpaRepository<Todo, Long>` (`src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`).

### Existing APIs/data flows (as present)

Base path: `/api/todos` (`TodoController`).

- `GET /api/todos` → `TodoService.getAllTodos()` → `TodoRepository.findAll()`
- `POST /api/todos` (accepts `Todo` JSON) → `TodoService.saveTodo(todo)` → `TodoRepository.save(todo)`
- `DELETE /api/todos/{id}` → `TodoService.deleteTodo(id)` → `TodoRepository.deleteById(id)`
- `PUT /api/todos/{id}/completed` → `TodoService.updateTodo(id)` (loads todo, sets `completed=true`, saves)

### Deployment approach (if present)

- Local run via `./mvnw spring-boot:run` (`README.md`)
- Docker build/run via `Dockerfile` and commands in `README.md`
- No CI/CD pipeline files observed in repository tree.

## Jira Story Breakdown

> Stories provided:
> - KAN-97: Add due date & priority support + optional filtering/sorting endpoint
> - KAN-98: Add tags support and bulk operations

### KAN-97 — Add due date & priority support for todos (with optional filtering/sorting endpoint)

**Description (from story):**
- Add optional fields to `Todo`: `dueDate` (date/time) and `priority` (LOW/MEDIUM/HIGH).
- Keep existing endpoints compatible; add new endpoint `GET /api/todos/search?...` supporting filtering by `completed`, `priority`, `dueBefore` and sorting by `dueDate` and/or `priority`.
- No UI work.

**Acceptance Criteria (from story):**
- `Todo` includes nullable `dueDate` and `priority` and is persisted via JPA/H2.
- `POST /api/todos` accepts payloads with/without new fields; existing payload remains valid.
- New `GET /api/todos/search` supports filtering and sorting as described.
- `GET /api/todos` behavior unchanged (returns all todos).
- Tests cover create with new fields, search/filter/sort, and regression for `GET /api/todos`.

**Mapping to existing modules/components:**
- Entity changes: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- Controller changes/new endpoint: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- Service logic: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- Repository querying: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- Tests: `src/test/java/...` (currently only `ToDoApplicationTests.java`)

### KAN-98 — Add tags support and bulk operations (bulk complete/delete) for todos

**Description (from story):**
- Add optional tags array to todos (e.g., `["work", "home"]`).
- Add additive bulk endpoints:
  - `PUT /api/todos/bulk/completed` body `{ "ids": [1,2,3] }`
  - `DELETE /api/todos/bulk` body `{ "ids": [1,2,3] }`
- Optional: bulk-by-tag variants.

**Acceptance Criteria (from story):**
- Tags persisted (e.g., `@ElementCollection` or equivalent), optional.
- `POST /api/todos` accepts payloads with/without tags.
- Bulk endpoints validate input, return appropriate status codes, and return clear results (count + ids).
- Existing single-item endpoints unchanged.
- Tests cover tags persistence and bulk operations.

**Mapping to existing modules/components:**
- Entity changes: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- Controller additions: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- Service additions (transactional bulk ops): `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- Repository additions (optional, for tag-based queries): `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- Tests: `src/test/java/...`

## Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Exact `dueDate` type/format (date vs datetime; timezone expectations; string format) | `Todo.java`, `TodoController.java`, `README.md` (no mention) | Client/server serialization bugs; inconsistent filtering | Use Java time type supported by Jackson defaults (e.g., `java.time.OffsetDateTime` or `LocalDateTime`) and accept ISO-8601 strings; keep field nullable | Stakeholder/API consumer review + add contract/integration tests demonstrating accepted formats |
| Exact priority domain (LOW/MEDIUM/HIGH?) and sorting precedence | Story suggests LOW/MEDIUM/HIGH; repo has no enum | Sort results may not match expectations | Implement priority as enum with explicit order (LOW < MEDIUM < HIGH) but keep field nullable; document order in endpoint contract | Confirm with product owner; add tests for sorting order |
| Search endpoint query parameter names and allowed values | Story gives example but not strict contract | Incompatible client integration | Implement minimal, explicit params exactly as in story (`completed`, `priority`, `dueBefore`, `sort`) and keep extensible | API review; add README update in future (out-of-scope in this PR) |
| Whether bulk endpoints should be idempotent and how to handle missing IDs | No existing bulk patterns | Clients may rely on strict error vs partial success | Default to partial success with reporting: return lists of updated/deleted IDs and list of not-found IDs; use 200 for valid request | Stakeholder decision; integration tests for missing IDs behavior |
| Response schema for bulk operations (count only vs detailed) | No precedent in repo | Client mismatch | Return a small JSON response with `requestedIds`, `processedIds`, `notFoundIds`, `processedCount` | Confirm with API consumers; add OpenAPI later if adopted |
| Tags storage model (string set? list? normalization?) | No tag support exists | Duplicate tags, casing issues | Store as collection of strings (preserve input) with minimal normalization; optional conservative normalization: trim whitespace | Decide with stakeholder; add tests for persistence and retrieval |
| Whether to implement optional bulk-by-tag variants | Story labels it optional | Scope creep | Defer bulk-by-tag endpoints unless explicitly required; focus on required ids-based bulk operations | Confirm with stakeholder; create follow-up story if needed |
| Database migration strategy | H2 in-memory; no Flyway/Liquibase present | Future persistence migration issues | Rely on Hibernate auto-DDL for H2; avoid introducing migration tooling in this scope | Review deployment targets; if persistent DB later, add migration tool in a dedicated task |
| Security/auth requirements | None present (no Spring Security dependency) | Potential unauthorized bulk operations risk | Keep unchanged (no auth added) but note as risk; recommend adding auth as separate initiative | Security review; threat model for production deployment |

## Implementation Plan (Story-by-Story)

### Sizing method

- **Story Points (SP)** using a simple scale: **1, 2, 3, 5, 8**
  - 1 = tiny additive change, minimal tests
  - 3 = moderate change touching multiple layers + tests
  - 5 = multi-layer change with new query logic + robust tests
  - 8 = larger change with tricky data modeling or multiple endpoints

### KAN-97 Implementation Plan

#### Objective
Add optional `dueDate` and `priority` fields to todos and provide a new **additive** search endpoint for filtering/sorting, without changing existing endpoint behavior.

#### Proposed Approach
- Extend the `Todo` JPA entity with nullable fields:
  - `dueDate`: a Java time type supported by Jackson + JPA
  - `priority`: enum (LOW/MEDIUM/HIGH) or string with validation; prefer enum for correctness
- Keep `POST /api/todos` unchanged in signature (`@RequestBody Todo todo`). Since it binds directly to the entity, new fields will be auto-bound when present.
- Add `GET /api/todos/search` in `TodoController`.
- Implement search in `TodoService`:
  - Interpret query parameters as optional filters
  - Delegate to repository methods or Specifications (if introduced)
- Repository strategy (conservative/minimal):
  - Add a small set of derived query methods to cover combinations OR use `JpaSpecificationExecutor`.
  - **Decision:** prefer `JpaSpecificationExecutor` for combinatorial filtering without exploding methods. This is additive and localized.

#### Impacted Areas (with file path hints)
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- Tests under `src/test/java/...`

#### Data model / API changes (conceptual only)
- **Entity:**
  - Add `dueDate` (nullable)
  - Add `priority` (nullable)
- **New endpoint (conceptual contract):**
  - `GET /api/todos/search`
    - Query params:
      - `completed` (boolean; optional)
      - `priority` (LOW|MEDIUM|HIGH; optional)
      - `dueBefore` (date/datetime; optional)
      - `sort` (optional) — support `dueDate`, `priority`, with optional direction (e.g., `dueDate,asc`)
    - Response: list of `Todo` (same shape as existing GET), filtered/sorted.

#### UI/UX impacts
- None (API-only repository; story explicitly out of scope).

#### Integration points / external dependencies
- Jackson JSON serialization (Spring Boot defaults)
- Spring Data JPA query building
- H2 database schema auto-generation

#### Security / privacy / compliance considerations
- No PII introduced.
- New fields (`dueDate`, `priority`) are not sensitive.
- Consider request validation to avoid invalid enum values or invalid date formats causing 500s; prefer 400 with clear message.

#### Testing plan
- **Unit tests** (service layer):
  - Search logic interprets parameters correctly (if separated from repository).
- **Integration tests** (recommended given current minimal test suite):
  - Create todos with/without `dueDate`/`priority` and verify persistence.
  - Call `GET /api/todos/search` with:
    - no params (should return all, but via search endpoint)
    - `completed=true`
    - `priority=HIGH`
    - `dueBefore=<date>`
    - combinations + sorting
  - Regression: `GET /api/todos` returns all items regardless of dueDate/priority presence.

#### Rollout strategy
- Additive DB columns: safe with Hibernate DDL auto-update for H2.
- Additive endpoint: safe.
- Optional: feature flag via Spring property to enable/disable `/search` endpoint mapping (only if needed; not required by story).

#### Effort estimate
- **KAN-97: 5 SP** (entity update + specification querying + controller/service changes + integration tests).

#### Definition of Done checklist
- [ ] `Todo` supports nullable `dueDate` and `priority` persisted via JPA
- [ ] `POST /api/todos` continues to accept legacy payloads unchanged
- [ ] `GET /api/todos/search` implemented with filtering + sorting
- [ ] Existing endpoints unchanged in behavior
- [ ] Automated tests added/updated and pass (`./mvnw test`)
- [ ] Endpoint contract documented (at least via controller method JavaDoc or README in follow-up)

### KAN-98 Implementation Plan

#### Objective
Add optional tags to todos and provide new additive bulk endpoints for completing and deleting multiple todos in one request, without impacting existing single-item endpoints.

#### Proposed Approach
- Extend the `Todo` entity with an optional tags collection.
  - Prefer `@ElementCollection` of `String` for minimal schema complexity in JPA/H2.
- Add request/response DTOs for bulk operations (recommended) to avoid reusing entity types for bulk payloads.
  - Conservative: introduce small POJOs in controller package or a new `dto` package.
  - **Note:** This repo currently has no DTO layer; adding DTOs is additive but introduces new structure. Alternative: accept `Map<String, List<Long>>` payloads in controller. Prefer DTOs for validation and clarity.
- Add controller endpoints:
  - `PUT /api/todos/bulk/completed`
  - `DELETE /api/todos/bulk`
- Implement service methods:
  - Validate ids list non-empty
  - Fetch existing todos by ids
  - Update completed flag (bulk complete) and save
  - Delete found ids (bulk delete)
  - Return structured result including not-found IDs
- Add transactional boundary at service layer for bulk operations to ensure consistency.

#### Impacted Areas (with file path hints)
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- Potentially `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (if adding helper query methods)
- Tests under `src/test/java/...`

#### Data model / API changes (conceptual only)
- **Entity:** add `tags` as optional collection of strings.
- **New endpoints:**
  - `PUT /api/todos/bulk/completed`
    - Request: `{ "ids": [1,2,3] }`
    - Response (conceptual): `{ "requestedIds": [...], "processedIds": [...], "notFoundIds": [...], "processedCount": N }`
  - `DELETE /api/todos/bulk`
    - Request: `{ "ids": [1,2,3] }`
    - Response: similar structure.

#### UI/UX impacts
- None.

#### Integration points / external dependencies
- JPA element collection mapping
- Spring MVC request body binding + validation

#### Security / privacy / compliance considerations
- Bulk endpoints amplify impact of accidental/malicious calls; without auth this remains an open risk (but out-of-scope to change).
- Input validation is essential (reject empty ids; limit max ids per request as a defensive measure—decision pending).

#### Testing plan
- **Integration tests**:
  - Create todo with tags; retrieve via `GET /api/todos` to confirm tags persist/serialize.
  - Bulk complete:
    - Create multiple todos, call bulk completed, verify all updated
    - Include a non-existent id, verify `notFoundIds` behavior
  - Bulk delete:
    - Create multiple todos, call bulk delete, verify repository count decreases / items missing
  - Regression: existing single endpoints still work.

#### Rollout strategy
- Additive field + additive endpoints.
- If concerned about payload size, add a configurable server-side limit (future enhancement); for now document as risk.

#### Effort estimate
- **KAN-98: 5 SP** (entity mapping + new endpoints + transactional service logic + tests).

#### Definition of Done checklist
- [ ] `Todo` supports optional tags persisted via JPA
- [ ] `POST /api/todos` accepts tags optionally without breaking legacy clients
- [ ] Bulk complete and bulk delete endpoints added with validation and clear response
- [ ] Existing endpoints unchanged in behavior
- [ ] Automated tests pass

## Milestones & Sequencing

1. **Milestone A — Data model extensions + compatibility checks (KAN-97 + KAN-98 prerequisites)**
   - Add new optional fields to `Todo` (`dueDate`, `priority`, `tags`).
   - Add regression tests verifying legacy create/list/complete/delete remain functional.
   - Rationale: de-risk schema + serialization early.

2. **Milestone B — KAN-97 Search endpoint**
   - Implement repository query approach (Specifications) and `/api/todos/search`.
   - Add integration tests for filter/sort.
   - Rationale: search complexity is higher; isolate and validate.

3. **Milestone C — KAN-98 Bulk operations**
   - Implement `/api/todos/bulk/completed` and `/api/todos/bulk`.
   - Add integration tests for bulk behaviors.

## Risks & Mitigations

- **Risk: Date/time parsing issues for `dueDate`**
  - Mitigation: use ISO-8601 formats; add negative tests for invalid values returning 400.
- **Risk: Priority sorting ambiguity**
  - Mitigation: define explicit enum order and test; document.
- **Risk: Bulk endpoints deleting/updating unintended items**
  - Mitigation: validate ids list; consider max ids limit; return detailed result for transparency.
- **Risk: No authentication/authorization**
  - Mitigation: document as out-of-scope; recommend adding Spring Security and role-based access later.
- **Risk: Repository currently binds entity directly in controller**
  - Mitigation: keep additive fields nullable; consider DTOs for new endpoints to avoid over-posting in future.

## QA / Validation Strategy

- Use local dev environment with H2 (`application.properties`) and run:
  - `./mvnw test`
  - `./mvnw spring-boot:run` and manual smoke tests via curl/Postman.
- Test data needs (conceptual):
  - Mix of completed/uncompleted todos
  - Mix of priorities and due dates
  - Todos with and without tags
- Smoke checks:
  - Create legacy todo payload (title + completed) → ensure 200 and returned object
  - `GET /api/todos` returns all
  - New endpoints behave correctly and do not affect existing ones

## Release / Deployment Notes

- Docker image build should remain unchanged (no runtime deps added).
- No CI/CD files observed; if GitHub Actions is added later, include running `./mvnw test`.
- Observability/logging: not present; consider adding structured logs around bulk ops in future.

## Open Decisions

- Decide and document the exact `dueDate` type and accepted serialization format (OffsetDateTime vs LocalDateTime).
- Confirm priority enum values and sorting precedence.
- Confirm desired behavior for bulk endpoints when some IDs are missing (partial success vs fail-fast).
- Decide whether to enforce max number of IDs per bulk request (and what limit).
- Decide whether tags should be normalized (trim/lowercase) or stored as-is.
