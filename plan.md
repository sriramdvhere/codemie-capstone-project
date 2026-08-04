# Implementation Plan for KAN Jira Stories (Todo API Enhancements)
**Date:** 2026-08-04

## Executive Summary
- The repository is a minimal Spring Boot 3.4 (Java 17) REST API for a simple Todo domain backed by Spring Data JPA and an in-memory H2 database.
- Current API exposes basic CRUD-ish operations: list all, create, delete, and a dedicated “mark completed” endpoint.
- The Jira stories add *additive* API capabilities: filtered/paginated listing, due dates + time-based list endpoints, edit/update endpoint, bulk actions, and lightweight stats.
- The plan preserves backward compatibility by **not changing existing endpoint behavior** (`GET /api/todos`, `PUT /api/todos/{id}/completed`, etc.).
- New capabilities will be implemented via **new endpoints** and **new repository/service methods**, keeping existing methods intact.
- Data model changes (Story KAN-82) introduce an optional `dueDate` on `Todo`, requiring a DB schema update strategy (unknown if using DDL auto or migrations).
- Paging/sorting will leverage Spring Data `Pageable`/`Page<T>` patterns; filtering can use derived queries or specification-style queries (kept minimal).
- Bulk operations will be implemented as best-effort actions with a response summary (requested vs processed vs not found) per acceptance criteria.
- Stats will be implemented via repository count queries to avoid loading all entities.
- Testing will be expanded beyond the current “context loads” test to include controller/service/repository behavior (unit + slice + integration).

## Current State Summary

### Repo structure
- `pom.xml` – Maven build, Spring Boot dependencies.
- `src/main/java/com/sriram/my/ToDoApplication.java` – Spring Boot entrypoint.
- Domain modules:
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
  - Entity: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- Configuration:
  - `src/main/resources/application.properties`
- Tests:
  - `src/test/java/com/example/demo/ToDoApplicationTests.java` (context-loads only; note it references `com.sriram.my.ToDoApplication`).

### Runtime/stack (evidence)
- Java 17 (`pom.xml` `<java.version>17</java.version>`)
- Spring Boot 3.4.1 (`pom.xml` parent `spring-boot-starter-parent`)
- Spring Web (REST): `spring-boot-starter-web`
- Spring Data JPA: `spring-boot-starter-data-jpa`
- Database: H2 in-memory (`application.properties` `jdbc:h2:mem:testdb`, `spring.h2.console.enabled=true`)
- Containerization: `Dockerfile` builds with Maven + runs jar on OpenJDK 17.

### Key domains/modules
- **Todo** entity with fields:
  - `id: Long` (generated)
  - `title: String`
  - `completed: Boolean` default `false`
  - Evidence: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- Service layer is a thin wrapper over repository with an `updateTodo(id)` method that sets `completed=true`.
  - Evidence: `TodoService.updateTodo(long id)`

### Existing APIs / data flows (as implemented today)
- Base route: `/api/todos` (`TodoController`)
  - `GET /api/todos` → `TodoService.getAllTodos()` → `TodoRepository.findAll()`
  - `POST /api/todos` (body: `Todo`) → `TodoService.saveTodo(todo)` → `TodoRepository.save(todo)`
  - `DELETE /api/todos/{id}` → `TodoService.deleteTodo(id)` → `TodoRepository.deleteById(id)`
  - `PUT /api/todos/{id}/completed` → `TodoService.updateTodo(id)` → loads entity, sets completed true, saves

### Deployment approach (evidence)
- Docker multi-stage build in `Dockerfile`:
  - Build: `mvn clean package`
  - Run: `java -jar /usr/local/lib/todoapp.jar` on port `8080`
- No CI/CD workflow files were found at repository root (searched root listing only).

## Jira Story Breakdown

> Source stories as provided: KAN-81 … KAN-85.

### KAN-81 — Add advanced Todo listing filters + pagination/sorting endpoint
- **Description (provided):** Add a new search/list capability via query parameters to filter by `completed`, search by `title` contains, and support pagination + sorting (`page`, `size`, `sort`). Must not change existing `GET /api/todos`.
- **Acceptance Criteria (provided):**
  - New endpoint exists (e.g., `GET /api/todos/search`) supporting optional `completed`, `q`, `page`, `size`, `sort`.
  - Returns paged result (`Page<Todo>` or DTO)
  - No filters returns same logical set as `findAll()` but paged
  - Existing `GET /api/todos` remains unchanged
  - Adds new repository/service methods without altering existing ones
- **Module mapping (evidence):**
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
  - Entity: `src/main/java/com/sriram/my/todo/app/model/Todo.java`

### KAN-82 — Add Todo due date and “overdue/ upcoming” query endpoints
- **Description (provided):** Add optional `dueDate` to Todo and new endpoints for overdue and upcoming (next N days). Keep create compatible.
- **Acceptance Criteria (provided):**
  - Optional `dueDate` persisted via JPA
  - `POST /api/todos` works without dueDate
  - `GET /api/todos/overdue` returns incomplete todos with dueDate < now/today excluding null dueDate
  - `GET /api/todos/upcoming?days=N` returns incomplete todos due within next N days excluding null dueDate
  - Existing endpoints unchanged
- **Module mapping (evidence):**
  - Entity change: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
  - New controller endpoints: `TodoController.java`
  - Service/repository support: `TodoService.java`, `TodoRepository.java`

### KAN-83 — Add update/edit Todo endpoint (title and optional fields) without changing completion behavior
- **Description (provided):** Add `PUT /api/todos/{id}` to update mutable fields (min: title; dueDate if story 2 added). Completion remains controlled by existing `/completed` route.
- **Acceptance Criteria (provided):**
  - New update endpoint exists and returns updated todo
  - 404 when id not found
  - Does not implicitly change `completed` unless explicitly provided (and if provided, only here)
  - Existing `PUT /api/todos/{id}/completed` unchanged
- **Module mapping:** controller/service/repository/entity (same as above)

### KAN-84 — Add bulk operations (bulk complete and bulk delete) for Todos
- **Description (provided):** Add bulk endpoints that accept list of IDs.
- **Acceptance Criteria (provided):**
  - `POST /api/todos/bulk/complete` accepts `{ ids: [...] }`
  - `POST /api/todos/bulk/delete` accepts `{ ids: [...] }`
  - Response includes summary: `requestedCount`, `processedCount`, `notFoundIds` without failing entire request when some IDs missing
  - Existing single-item endpoints unchanged
- **Module mapping:** controller/service/repository

### KAN-85 — Add lightweight Todo statistics endpoint (counts by status)
- **Description (provided):** Add read-only stats endpoint: total/completed/active, plus overdue/dueSoon if dueDate exists.
- **Acceptance Criteria (provided):**
  - `GET /api/todos/stats` returns JSON with `total`, `completed`, `active`
  - If dueDate exists, additionally `overdue` and `dueSoon` (window defined)
  - Implement via count queries
  - Existing endpoints unchanged
- **Module mapping:** controller/repository (+ service optional)

## Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Whether paging response should be Spring `Page<Todo>` directly or a custom DTO wrapper | `TodoController.java` currently returns `List<Todo>`; no DTO patterns found | Returning `Page<Todo>` may expose Spring paging JSON shape that clients may not want | Prefer a **dedicated response DTO** for the new endpoints only (e.g., `{items,page,size,totalElements,totalPages,sort}`), leaving existing endpoints unchanged | Agree response contract with API consumers; add contract tests once decided |
| Exact query parameter names and semantics for sorting (`sort`) | No existing query parsing patterns in repo | Client incompatibility | Follow Spring’s common pattern (`sort=field,asc|desc`) and document in endpoint description; keep limited allowed fields (e.g., `id`, `title`, `completed`, `dueDate`) | Validate with consumer / API doc review |
| Due date type and timezone semantics (`LocalDate` vs `Instant`) | `Todo.java` currently has only primitives; no date/time usage in repo | Overdue/upcoming could behave unexpectedly around timezones | Choose `LocalDate` for minimal timezone ambiguity with “today/next N days” semantics; make decision reversible by keeping endpoints date-based, not time-of-day-based | Stakeholder review; verify business expectation “date” vs “timestamp” |
| DB schema management approach (Hibernate DDL auto vs migrations) | `application.properties` has no `spring.jpa.hibernate.ddl-auto`; no Flyway/Liquibase deps in `pom.xml` | Introducing `dueDate` may not persist as expected in non-dev environments | Assume **Hibernate auto-DDL in dev**; plan calls out that production-like env should adopt migrations later; keep plan incremental | Run app locally / in CI to confirm DDL behavior; inspect logs for schema update |
| Error handling/HTTP status conventions (e.g., 404 vs 500) | Current controller methods return `void` or entity; service throws `RuntimeException` on not found | Current behavior might yield 500 instead of 404 | For new endpoints, add explicit 404 mapping (e.g., `ResponseEntity`); do not change existing endpoint behavior unless required by story | API tests verifying status codes; review current error responses |
| Bulk operation transactional behavior | No transaction annotations/patterns in code | Partial updates/deletes could surprise clients | Implement best-effort per AC, returning `notFoundIds`; keep operations idempotent; avoid requiring all-or-nothing semantics | Document behavior; add integration tests covering mixed IDs |
| Stats “dueSoon” window (fixed vs parameterized) | Story mentions parameterized or fixed window “documented” | Misalignment of product expectations | Default to a **fixed 7-day window** for `dueSoon` if dueDate exists; keep option open to add `days` query param later without breaking | Confirm with stakeholders; add API doc note and telemetry if available |
| Ownership/multi-user scoping of todos (per-user vs global) | No auth, no user fields, no security configuration | Filtering/stats may unintentionally aggregate across users if later added | Keep all endpoints global as current behavior; structure plan to add user scoping later behind auth without breaking contracts | Re-evaluate once auth story exists; add feature flag for scoping if introduced |

## Implementation Plan (Story-by-Story)

### Estimation method
- **Story points (SP)**: 1 (XS), 2 (S), 3 (M), 5 (L), 8 (XL)
  - 1: small controller/repo change + tests
  - 3: multi-layer change + new DTOs + tests
  - 5: entity change + multiple endpoints + integration tests

---

### KAN-81 — Filtered + paginated/sorted listing endpoint

**Objective**
- Add an additive listing endpoint that supports filtering by completion, searching by title substring, and pagination/sorting—without altering `GET /api/todos`.

**Proposed Approach**
- Add new controller method (e.g., `GET /api/todos/search`) that accepts optional query params:
  - `completed` (Boolean)
  - `q` (String, title contains)
  - `page` (int, default 0)
  - `size` (int, default e.g. 20)
  - `sort` (string or rely on Spring `Pageable`)
- Use Spring Data `Pageable` to handle page/size/sort parsing.
- Add service method `searchTodos(completed, q, pageable)`.
- Add repository methods (minimal set) using derived queries:
  - `Page<Todo> findByCompleted(Boolean completed, Pageable pageable)`
  - `Page<Todo> findByTitleContainingIgnoreCase(String title, Pageable pageable)`
  - `Page<Todo> findByCompletedAndTitleContainingIgnoreCase(Boolean completed, String title, Pageable pageable)`
  - Fallback: `findAll(pageable)`
- Return a dedicated response DTO for the new endpoint only (see Unknowns & Decisions).

**Impacted Areas (path hints)**
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- (New) DTO package (not present today): likely `src/main/java/com/sriram/my/todo/app/model/dto/...` or similar (to be decided).

**Data model / API changes (conceptual only)**
- New endpoint: `GET /api/todos/search`
- Response (conceptual):
  - `items: Todo[]`
  - `page, size, totalElements, totalPages`
  - optionally `sort`

**UI/UX impacts**
- No UI found in repo; API-only change.

**Integration points / external dependencies**
- Spring Data JPA paging.

**Security / privacy / compliance considerations**
- No auth currently; endpoint exposes the same data as `GET /api/todos` but with better boundedness.
- Validate query params to prevent extreme `size` (limit max page size).

**Testing plan**
- Repository tests (data-jpa slice) for each query combination.
- Controller tests (webmvc slice) verifying:
  - default paging
  - filtering by `completed`
  - search by `q`
  - combined filtering
  - invalid page/size handling (e.g., negative values) based on chosen validation.
- Integration test (SpringBootTest) with H2 verifying end-to-end JSON response shape.

**Rollout strategy**
- Additive endpoint only; no migration.
- Consider feature flag via configuration property (optional) if risk-averse (keep reversible).

**Effort estimate**
- **3 SP (M)**

**Definition of Done checklist**
- [ ] New endpoint exists and documented in code comments / README (if present)
- [ ] Existing endpoints unchanged
- [ ] Pagination default + max size enforced
- [ ] Tests added for filtering/paging
- [ ] Code review completed

---

### KAN-82 — Add `dueDate` + overdue/upcoming endpoints

**Objective**
- Persist an optional due date for a todo and expose time-based list endpoints.

**Proposed Approach**
- Add nullable `dueDate` field to `Todo` (decision: `LocalDate`).
- Ensure JSON serialization/deserialization works with Spring Boot defaults (Jackson JavaTime module is typically included in Boot 3, but validate).
- Add repository queries:
  - Overdue: incomplete + dueDate before today
  - Upcoming: incomplete + dueDate between today and today+N
- Add controller endpoints:
  - `GET /api/todos/overdue`
  - `GET /api/todos/upcoming?days=N` (validate N bounds; default if missing is unknown—see below)
- Keep `POST /api/todos` backward compatible (dueDate omitted allowed).

**Impacted Areas**
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- Potentially configuration/tests for date serialization.

**Data model / API changes (conceptual only)**
- Entity adds field: `dueDate` (nullable)
- API:
  - `POST /api/todos` accepts `{title, completed?, dueDate?}`
  - `GET /api/todos/overdue` returns list of todos
  - `GET /api/todos/upcoming?days=N` returns list of todos

**UI/UX impacts**
- None in repo.

**Integration points / external dependencies**
- Database column creation for dueDate.

**Security / privacy / compliance considerations**
- None beyond existing.

**Testing plan**
- Repository tests verifying date comparisons in H2.
- Controller tests verifying `days` query param parsing and bounds.
- Integration test verifying dueDate round-trip via create + query.

**Rollout strategy**
- Add nullable column; should be backward compatible.
- If DDL auto-update is not enabled in some environments, plan a migration step later (unknown).

**Effort estimate**
- **5 SP (L)**

**Definition of Done checklist**
- [ ] `dueDate` persisted and optional
- [ ] Existing create works without dueDate
- [ ] `/overdue` and `/upcoming` implemented and tested
- [ ] Date handling documented (today definition)

---

### KAN-83 — Add update/edit endpoint for Todo

**Objective**
- Allow editing todo fields without changing semantics of the “mark completed” endpoint.

**Proposed Approach**
- Add `PUT /api/todos/{id}` endpoint.
- Introduce an update request DTO (conceptual) that includes:
  - `title` (optional or required—unknown; conservative: optional but validate at least one field present)
  - `dueDate` (optional, if KAN-82 implemented)
  - `completed` (optional; AC says if provided, respected only here)
- Service method loads entity, applies provided fields, saves.
- Return `ResponseEntity<Todo>` and 404 if not found.

**Impacted Areas**
- `TodoController.java`, `TodoService.java`, `Todo.java`

**Data model / API changes (conceptual only)**
- New endpoint: `PUT /api/todos/{id}`
- Request body: update DTO (separate from entity to avoid accidentally allowing updates to immutable fields).

**UI/UX impacts**
- None in repo.

**Integration points / external dependencies**
- None.

**Security / privacy / compliance considerations**
- Avoid mass assignment by not binding the entity directly (use DTO).

**Testing plan**
- Controller tests:
  - update title
  - update dueDate (if present)
  - update completed via this endpoint
  - ensure `/completed` still works and is unaffected
  - 404 path

**Rollout strategy**
- Additive endpoint only.

**Effort estimate**
- **3 SP (M)** (5 SP if dueDate and validation complexity increases)

**Definition of Done checklist**
- [ ] New update endpoint returns updated Todo
- [ ] 404 on missing id
- [ ] No behavioral change to `/completed`
- [ ] DTO-based request handling

---

### KAN-84 — Bulk complete and bulk delete

**Objective**
- Reduce client round trips by enabling batch completion and deletion.

**Proposed Approach**
- Add two controller endpoints:
  - `POST /api/todos/bulk/complete`
  - `POST /api/todos/bulk/delete`
- Request DTO: `{ ids: List<Long> }`
- Service logic:
  - For each id: check existence; record not-found IDs.
  - For complete: set completed true and save.
  - For delete: delete existing.
- Return summary DTO: `{ requestedCount, processedCount, notFoundIds }`.
- Use transactions if desired for consistency, but keep best-effort semantics as AC suggests.

**Impacted Areas**
- `TodoController.java`
- `TodoService.java`
- `TodoRepository.java` (may add `findAllById` usage; no new method required, but optional)

**Data model / API changes (conceptual only)**
- Two new endpoints plus request/response DTOs.

**UI/UX impacts**
- None in repo.

**Integration points / external dependencies**
- None.

**Security / privacy / compliance considerations**
- Input validation: max number of IDs per request to prevent abuse.

**Testing plan**
- Controller/integration tests with:
  - all IDs valid
  - some invalid IDs
  - empty list handling

**Rollout strategy**
- Additive endpoints only.

**Effort estimate**
- **3 SP (M)**

**Definition of Done checklist**
- [ ] Bulk endpoints accept ids list
- [ ] Summary response returned
- [ ] Partial success supported (notFoundIds)
- [ ] Existing single endpoints unchanged

---

### KAN-85 — Statistics endpoint

**Objective**
- Provide counts for total/completed/active (and dueDate-based counts if available) without loading all todos.

**Proposed Approach**
- Add controller endpoint `GET /api/todos/stats`.
- Repository count methods:
  - `long count()`
  - `long countByCompletedTrue()`
  - `long countByCompletedFalse()`
  - If dueDate exists:
    - overdue count: incomplete + dueDate < today
    - dueSoon count: incomplete + dueDate between today and today+7 (decision; see Unknowns)
- Response DTO: `{ total, completed, active, overdue?, dueSoon? }`

**Impacted Areas**
- `TodoController.java`
- `TodoRepository.java`
- `TodoService.java` (optional; may keep logic in service for consistency)

**Data model / API changes (conceptual only)**
- New endpoint: `GET /api/todos/stats`

**UI/UX impacts**
- None in repo.

**Integration points / external dependencies**
- None.

**Security / privacy / compliance considerations**
- None beyond existing.

**Testing plan**
- Repository tests verifying count queries.
- Integration test with seeded todos for expected counts.

**Rollout strategy**
- Additive endpoint only.

**Effort estimate**
- **2 SP (S)** (3 SP if dueDate counts included)

**Definition of Done checklist**
- [ ] Stats endpoint returns required fields
- [ ] Uses count queries
- [ ] Tests validate counts

## Milestones & Sequencing

### Milestone 1 — Foundational listing improvements (KAN-81)
- Rationale: Improves scalability of reads, establishes paging/sorting patterns that other endpoints can reuse.
- Dependencies: none.

### Milestone 2 — Due dates + time-based views (KAN-82)
- Rationale: Adds new core capability (data model + new list endpoints).
- Dependencies: none, but pairs well after paging patterns are established.

### Milestone 3 — CRUD completeness & batch efficiency (KAN-83, KAN-84)
- Rationale: Editing and bulk actions are common UI needs; can leverage dueDate field if present.
- Dependency: KAN-83 can be independent; if it must update dueDate, depends on KAN-82.

### Milestone 4 — Reporting (KAN-85)
- Rationale: Low risk, quick value; can optionally include dueDate-based counts after KAN-82.

## Risks & Mitigations
- **Risk: Breaking existing clients by altering existing endpoints**
  - Mitigation: implement additive endpoints only; do not change `GET /api/todos` and `/completed` behavior.
- **Risk: Date/time ambiguity for overdue/upcoming**
  - Mitigation: choose `LocalDate` and define comparisons relative to server date; document; add tests.
- **Risk: Large page sizes causing performance issues**
  - Mitigation: enforce maximum `size` and validate inputs.
- **Risk: Inconsistent test package names (current test uses `com.example.demo`)**
  - Mitigation: add new tests in correct package aligned to `com.sriram.my...` or keep consistent; confirm test discovery.
- **Risk: Schema updates not applied in some deployment environments**
  - Mitigation: call out migration need; validate with docker build/run; observe schema logs.

## QA / Validation Strategy
- Environments:
  - Local dev using H2 in-memory (as configured in `application.properties`).
  - Container run via `Dockerfile` to validate build + runtime.
- Test data:
  - Seed a small set of todos (completed/incomplete, various titles, with/without due dates) within tests.
- Smoke checks (manual):
  - Start app (`./mvnw spring-boot:run` or docker run) and call endpoints with curl/Postman:
    - verify `GET /api/todos` unchanged
    - verify new endpoints return expected JSON

## Release / Deployment Notes
- No CI workflows found; rely on Maven build (`mvn test` / `mvn package`) and Docker build.
- Observability/monitoring not present; minimal logging can be used during validation (no plan to add observability code).
- H2 in-memory implies data resets per restart; validate that stakeholders understand this for demo vs production.

## Open Decisions
- Confirm paging response contract (Spring `Page` vs custom DTO) for KAN-81.
- Confirm dueDate type/format (`LocalDate` ISO-8601 vs timestamp) and “today” definition.
- Confirm upcoming window parameter behavior when `days` is omitted and acceptable bounds for `days`.
- Confirm whether update endpoint should allow changing `completed` and how partial updates should behave.
- Confirm dueSoon definition for stats (fixed 7 days vs parameter).
