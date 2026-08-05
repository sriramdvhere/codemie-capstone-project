# Implementation Plan for Jira Stories (KAN-92 – KAN-96)
Date: 2026-08-05

## Executive Summary

- Scope: 5 additive backend enhancement stories for a Spring Boot Todo REST API.
- Key goal: add server-side querying (filter/search/sort/pagination) and bulk operations while keeping existing endpoint behavior unchanged when called in the current form.
- Backwards-compatibility: `GET /api/todos` with no query params remains full-list return (as today). Existing `PUT /api/todos/{id}/completed` remains as-is (sets `completed=true`).
- Data/persistence: extend Todo entity with optional metadata (dueDate, priority) and persist to H2 via Spring Data JPA.
- API discoverability: introduce Swagger/OpenAPI generation for all endpoints and DTOs.
- Testing: expand test coverage beyond the current context-loads smoke test to verify no-params behavior, filter/pagination, updates, metadata persistence, and bulk endpoints (integration/controller-level).
- Risk management: favor non-breaking changes by adding new endpoints instead of reshaping existing responses. Where new response formats are needed (e.g., paged results), keep the default return as today and only use a new format when page params are present.
- Delivery: propose milestone-sequenced delivery (Querying → Updates → Metadata → Docs → Bulk) to minimize merge/review risk.

## Current State Summary

### Repo structure (evidence: repo root)

- `pom.xml` — Spring Boot Maven build (Java 17, Spring Boot 3.4.1).
- `src/main/java/com/sriram/my/ToDoApplication.java` — Spring Boot app entrypoint (base package `com.sriram.my`).
- `src/main/java/com/sriram/my/todo/app/` — main domain module for Todo app:
  - `controller/TodoController.java`
  - `service/TodoService.java`
  - `repository/TodoRepository.java`
  - `model/Todo.java`
- `src/main/resources/application.properties` — H2 in-memory datasource + H2 console enabled.
- `Dockerfile` — container build/run.
- `src/test/java/.../ToDoApplicationTests.java` — minimal Spring context-load test.

### Runtime/stack, frameworks, tooling (as evidenced)

- Java 17 (`pom.xml` property `java.version`).
- Spring Boot 3.4.1 (`spring-boot-starter-parent`).
- Spring Web + Spring Data JPA (`pom.xml` dependencies).
- H2 database runtime (`com.h2database:h2`).
- Testing: `spring-boot-starter-test` (JUnit 5 by default).
- Build/run:
  - `./mvnw spring-boot:run` (per `README.md`).
  - `./mvnw test` (per `README.md`).

### Key domains/modules

- Todo domain entity: `Todo` (`src/main/java/com/sriram/my/todo/app/model/Todo.java`).
- CRUD-like endpoints in `TodoController`:
  - `GET /api/todos` → `TodoService.getAllTodos()` → `TodoRepository.findAll()`.
  - `POST /api/todos` → `TodoService.saveTodo()`.
  - `DELETE /api/todos/{id}` → `TodoService.deleteTodo()`.
  - `PUT /api/todos/{id}/completed` → `TodoService.updateTodo()` sets `completed=true`.

### Existing APIs/data flows (if present)

- Current response shape for list: `List<Todo>` returned directly from controller (`TodoController#getAllTodos`).
- Current create uses entity as request body: `createTodo(@RequestBody Todo todo)`.
- Current error handling: `TodoService.updateTodo` throws `RuntimeException("Todo not found with id ...")`; controller does not map it to a structured 404.

### Deployment approach (if present)

- Docker build + run commands are provided in `README.md` and a `Dockerfile` exists.
- No explicit CI/CD config found at repo root (no `.github/workflows/*` in root listing).

## Jira Story Breakdown

> Jira stories were provided in chat context; repository evidence was searched for the referenced paths.

### KAN-92 — Add search, filter, and pagination for Todo listing endpoint

- **Description:** Add optional query parameters to `GET /api/todos` to support filtering by completion status, searching by title, pagination, and sorting. If no query params, behavior remains unchanged (return all todos).
- **Acceptance Criteria:**
  - `GET /api/todos` with no query parameters returns the same full list as current behavior.
  - `GET /api/todos?completed=true|false` returns only matching todos.
  - `GET /api/todos?query=<text>` performs a case-insensitive “contains” match on `title`.
  - `GET /api/todos?page=<n>&size=<m>` returns a paged result (documented response format), and does not impact the no-params behavior.
  - `GET /api/todos?sort=title,asc|desc` supports sorting (at least by `id` and `title`).
  - Automated tests cover: default behavior unchanged + at least one filter + pagination.
- **Repo mapping (file paths):**
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

### KAN-93 — Add update endpoints to edit Todo title and toggle completion state

- **Description:** Add new endpoints to (1) update a todo’s title and (2) set completion to true/false, without changing the existing completed endpoint behavior.
- **Acceptance Criteria:**
  - New endpoint `PUT /api/todos/{id}` updates the `title` (request body contains `title`); response returns the updated Todo.
  - New endpoint `PUT /api/todos/{id}/status` (or similar) accepts `{ "completed": true|false }` and updates completion accordingly.
  - `PUT /api/todos/{id}/completed` continues to set `completed=true` and behaves exactly as current implementation.
  - Requests for non-existent `{id}` return a 404 with a clear error message (new behavior for new endpoints).
  - Automated tests verify: existing endpoint unchanged + title update + status toggle.
- **Repo mapping (file paths):**
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`

### KAN-94 — Add due date and priority metadata to Todos with new endpoints to set/clear them

- **Description:** Extend the `Todo` entity with optional fields `dueDate` (e.g., `LocalDate`) and `priority` (e.g., enum LOW/MEDIUM/HIGH). Add endpoints to set/clear these fields for a todo.
- **Acceptance Criteria:**
  - `Todo` includes nullable `dueDate` and `priority` fields and persists them in H2 via JPA.
  - New endpoint(s) allow setting `dueDate` and `priority` for an existing todo and returning the updated Todo.
  - New endpoint(s) allow clearing `dueDate` and/or `priority`.
  - Creating a todo with the existing minimal payload (e.g., `{ "title": "X" }`) continues to work unchanged.
  - Automated tests validate persistence and backward compatibility for create/list.
- **Repo mapping (file paths):**
  - `src/main/java/com/sriram/my/todo/app/model/Todo.java`
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`

### KAN-95 — Provide OpenAPI/Swagger documentation for Todo REST API

- **Description:** Add OpenAPI documentation generation and Swagger UI, including schemas for `Todo` and any newly added request/response DTOs.
- **Acceptance Criteria:**
  - Swagger UI is available at a documented URL when the app runs locally.
  - OpenAPI spec is available at a documented URL.
  - Existing endpoints remain functional and unchanged.
  - API docs include endpoints, request bodies, response models, and error responses (at least 400/404 where applicable).
- **Repo mapping (file paths):**
  - `pom.xml`
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`

### KAN-96 — Add bulk operations for Todos (bulk delete and bulk completion)

- **Description:** Add new bulk endpoints to delete multiple todos by IDs and to mark multiple todos completed in a single request.
- **Acceptance Criteria:**
  - New endpoint `POST /api/todos/bulk-delete` accepts `{ "ids": [1,2,3] }` and deletes all existing IDs, returning a result summary (e.g., deletedIds, notFoundIds).
  - New endpoint `PUT /api/todos/bulk-completed` accepts `{ "ids": [1,2,3] }` and marks those todos completed, returning a result summary.
  - Existing single-item endpoints remain unchanged.
  - Bulk endpoints handle empty/invalid input with a 400 and a clear message.
  - Automated tests cover: bulk happy path + partial not-found + existing endpoints unchanged.
- **Repo mapping (file paths):**
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`

## Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Desired “paged result” response format for `GET /api/todos?page...` | `TodoController#getAllTodos` returns `List<Todo>`; no other list endpoints found | Changing response type could break clients | Keep **no-params** response exactly as today; when paging params exist, return a wrapper DTO (e.g., `{ items, page, size, totalElements, totalPages }`) rather than changing default list response | Stakeholder review of API contract; confirm via OpenAPI + consumer tests |
| Standard error response schema for new 400/404 cases | No `@ControllerAdvice` found in root scan; service throws raw `RuntimeException` | Inconsistent error payloads across endpoints | For new endpoints only, plan a minimal, consistent error body via `@ControllerAdvice` (reversible); keep existing endpoints unchanged | Validate with QA + OpenAPI examples |
| Query implementation technique (derived queries vs Specifications) | `TodoRepository.java` currently `JpaRepository<Todo, Long>` only | Derived queries may not scale if more filters are added | Start minimal: support required filters; if combining filters becomes complex, upgrade to `JpaSpecificationExecutor<Todo>` | Spike locally; add unit/integration tests around combined filters |
| Default sort when paging is used but sort omitted | No evidence | Different defaults can surprise clients | Default to `id,asc` only when paging is active; keep no-params path unchanged | Verify via tests and docs |
| Due date type and JSON format | Story suggests `LocalDate`; no existing date fields in repo | Wrong type can confuse clients | Use `LocalDate` (date-only) serialized as ISO date; keep nullable | Confirm in OpenAPI; sample request/response review |
| Priority enum values | Story suggests LOW/MEDIUM/HIGH | Wrong naming or persistence could create mismatch | Use enum `{LOW, MEDIUM, HIGH}` persisted as string; keep nullable | Confirm via DB inspection and docs |
| Swagger/OpenAPI library and endpoint paths | `pom.xml` has no Swagger deps | Wrong dependency/version could break build | Use Springdoc starter for Spring Boot 3 (`springdoc-openapi-starter-webmvc-ui`); document default endpoints `/swagger-ui/index.html` and `/v3/api-docs` | Run locally and verify URLs return 200 |
| Bulk endpoint transactional expectations | Not specified | Users may expect all-or-nothing | Implement best-effort per-id summary (`deletedIds/updatedIds/notFoundIds`) to satisfy AC with minimal coupling | Confirm expectation with stakeholder acceptance |

## Implementation Plan (Story-by-Story)

### Effort sizing method

- **T-shirt sizing**: XS (≤0.5 day), S (1–2 days), M (3–5 days), L (1–2 weeks). Includes dev + tests + review.

---

### KAN-92 — Search, filter, pagination, sorting for `GET /api/todos`

**Objective**
- Support optional filter/search/sort/pagination while preserving current behavior for no query params.

**Proposed approach**
- Update `TodoController#getAllTodos` to accept optional query params (`completed`, `query`, `page`, `size`, `sort`).
- Branching:
  - If no params are provided → call existing `todoService.getAllTodos()` and return `List<Todo>` unchanged.
  - If any param provided → call a new service method (conceptual) that returns either a paged wrapper DTO or sorted/filtered list depending on params.
- Repository:
  - Use Spring Data paging via `Pageable`.
  - Implement title search as case-insensitive contains.

**Impacted areas (paths)**
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

**Data model / API changes (conceptual only)**
- No DB schema change.
- Adds query parameters to list endpoint.
- Adds a paged response format only when paging params are present (per Unknowns decision).

**UI/UX impacts**
- None in repo.

**Integration points / external dependencies**
- Spring Data JPA: paging/sorting.

**Security / privacy / compliance considerations**
- Validate `page >= 0`, `size > 0`, and cap `size` to a maximum.
- Enforce reasonable `query` length.

**Testing plan**
- Integration tests (MockMvc) verifying:
  - Default no-params endpoint returns full list.
  - `completed=true` filter works.
  - `query=` contains search is case-insensitive.
  - Paging returns correct metadata and subset.
  - Sorting by title and id.

**Rollout strategy**
- Backwards compatible: no-params remains unchanged.

**Effort estimate**
- **M**.

**Definition of Done**
- [ ] AC met and documented.
- [ ] Default behavior unchanged.
- [ ] Tests added and passing.

---

### KAN-93 — Update endpoints (title update + completion toggle)

**Objective**
- Add `PUT /api/todos/{id}` (title update) and `PUT /api/todos/{id}/status` (set completed true/false), preserving existing completed endpoint behavior.

**Proposed approach**
- Controller:
  - Add `PUT /api/todos/{id}` with minimal request body `{ "title": "..." }`.
  - Add `PUT /api/todos/{id}/status` with `{ "completed": true|false }`.
- Service:
  - Add methods `updateTitle(id, title)` and `setCompleted(id, completed)`.
- Errors:
  - For new endpoints, return 404 with clear message when id not found.

**Impacted areas**
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`

**Data model / API changes (conceptual only)**
- Prefer request DTOs (new package) instead of reusing entity for partial updates.

**UI/UX impacts**
- None.

**Integration points**
- None.

**Security considerations**
- Validate title non-blank + reasonable max length.

**Testing plan**
- Integration tests:
  - Existing `PUT /{id}/completed` still sets completed=true.
  - Title update persists.
  - Status toggle sets true and false.
  - Missing id returns 404.

**Rollout strategy**
- Additive endpoints.

**Effort estimate**
- **S–M**.

**Definition of Done**
- [ ] Endpoints added.
- [ ] Existing endpoint unchanged.
- [ ] Tests passing.

---

### KAN-94 — Due date + priority metadata and set/clear endpoints

**Objective**
- Persist optional dueDate and priority for each Todo and provide endpoints to set/clear.

**Proposed approach**
- Entity:
  - Add nullable `dueDate` (`LocalDate`).
  - Add nullable `priority` enum `{LOW, MEDIUM, HIGH}`.
- Endpoints:
  - Provide minimal endpoints to set and clear fields; exact mapping can be selected during implementation (see Open Decisions) while meeting AC.

**Impacted areas**
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `TodoController.java`, `TodoService.java`, `TodoRepository.java`

**Data model / API changes (conceptual only)**
- DB: add two nullable columns.
- Create endpoint remains backward compatible with title-only payload.

**UI/UX impacts**
- None.

**Integration points**
- JPA schema generation in H2.

**Security considerations**
- Validate enum values; invalid input → 400.

**Testing plan**
- Integration tests:
  - Create with title-only still works.
  - Set dueDate/priority and verify returned/listed.
  - Clear fields and verify null.

**Rollout strategy**
- Additive schema changes.

**Effort estimate**
- **M**.

**Definition of Done**
- [ ] Metadata persists and endpoints set/clear.
- [ ] Backward compatibility verified.
- [ ] Tests passing.

---

### KAN-95 — OpenAPI/Swagger

**Objective**
- Provide interactive Swagger UI and OpenAPI spec for the REST API.

**Proposed approach**
- Add Springdoc dependency compatible with Spring Boot 3.
- Ensure schemas include Todo and new DTOs.
- Document error responses (400/404).

**Impacted areas**
- `pom.xml` (dependency), controllers/DTOs (annotations).

**Integration points**
- Springdoc OpenAPI.

**Security considerations**
- Consider a configuration toggle to disable Swagger endpoints in restricted environments (future-friendly).

**Testing plan**
- Smoke tests:
  - `GET /v3/api-docs` returns 200.
  - `GET /swagger-ui/index.html` returns 200.

**Rollout strategy**
- Additive.

**Effort estimate**
- **S**.

**Definition of Done**
- [ ] Swagger UI and spec reachable.
- [ ] Docs cover endpoints and models.

---

### KAN-96 — Bulk operations

**Objective**
- Add bulk delete and bulk completed endpoints with per-id summary.

**Proposed approach**
- Endpoints:
  - `POST /api/todos/bulk-delete` with `{ "ids": [...] }`.
  - `PUT /api/todos/bulk-completed` with `{ "ids": [...] }`.
- Response summary returns at least `deletedIds/updatedIds` and `notFoundIds`.

**Impacted areas**
- `TodoController.java`, `TodoService.java`, `TodoRepository.java`.

**Security considerations**
- Validate list is non-empty and cap max IDs per request.

**Testing plan**
- Integration tests:
  - Happy path.
  - Partial not-found.
  - Empty input → 400.

**Rollout strategy**
- Additive endpoints.

**Effort estimate**
- **M**.

**Definition of Done**
- [ ] Bulk endpoints implemented and documented.
- [ ] Input validation + tests.

## Milestones & Sequencing

1. Milestone 1: KAN-92 (querying)
2. Milestone 2: KAN-93 (core edits)
3. Milestone 3: KAN-94 (metadata)
4. Milestone 4: KAN-95 (OpenAPI/Swagger)
5. Milestone 5: KAN-96 (bulk operations)

## Risks & Mitigations

- Breaking list response by introducing paging: mitigate by keeping default list response unchanged and only using wrapper when paging params exist.
- Inconsistent errors across endpoints: mitigate by applying structured errors to new endpoints first.
- Bulk request abuse (large IDs list): mitigate via caps and validation.
- Swagger exposure: mitigate via optional config toggle.

## QA / Validation Strategy

- Use H2 in-memory DB for tests.
- Use integration tests with seeded data.
- Smoke check endpoints locally and (if added) Swagger URLs.

## Release / Deployment Notes

- Build: `./mvnw clean package`.
- Docker: rebuild image after dependency changes.

## Open Decisions

- Paged response contract for list endpoint when paging params present.
- Exact endpoint shapes for set/clear dueDate/priority.
- Whether to retrofit structured error responses to existing endpoints.
- Bulk operations transactional expectations.
