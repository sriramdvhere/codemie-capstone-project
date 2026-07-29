# Implementation Plan for Jira Stories (KAN-46 to KAN-50)

**Date:** 2026-07-29

## Executive Summary

- The repository is a small Spring Boot 3 (Java 17) REST API providing CRUD-ish Todo operations backed by Spring Data JPA and an in-memory H2 database.
- The Jira scope is additive and API-focused: introduce search with pagination/sorting, title editing, dueDate/priority enhancements with new due-date endpoints, bulk operations, and OpenAPI/Swagger docs.
- Existing endpoints must remain backwards-compatible, especially `GET /api/todos` which must continue to return the full list with no pagination/filters.
- The current codebase uses entity exposure directly in controller responses (`Todo` returned as JSON), which shapes the safest path: add new endpoints/DTOs without altering existing response payloads.
- Error handling is currently minimal (e.g., `RuntimeException` on missing Todo); the plan introduces consistent, non-breaking error responses for new endpoints and (optionally) aligns existing ones behind a shared exception handler.
- Data model changes (dueDate, priority) should be optional and nullable to avoid breaking existing rows; use JPA defaults and minimal migration assumptions.
- Bulk operations should be transactional and return a clear summary separating processed vs not-found IDs.
- Search should leverage Spring Data pagination (`Pageable`) and either derived queries or `JpaSpecificationExecutor` for composable filters.
- OpenAPI should be introduced via SpringDoc with a config toggle so docs can be disabled in certain environments.
- Testing should expand beyond the current context-load test: add repository tests and controller/service integration tests to cover each story’s acceptance criteria.

## Current State Summary

### Repo structure

- Root
  - `pom.xml`
  - `Dockerfile`
  - `src/main/java/com/sriram/my/ToDoApplication.java`
  - `src/main/java/com/sriram/my/todo/app/`
    - `controller/TodoController.java`
    - `service/TodoService.java`
    - `repository/TodoRepository.java`
    - `model/Todo.java`
  - `src/main/resources/application.properties`
  - `src/test/java/com/example/demo/ToDoApplicationTests.java`

### Runtime/stack, frameworks, tooling (evidence)

- Spring Boot 3.4.1 (`pom.xml`)
- Java 17 (`pom.xml` property `java.version=17`)
- Spring Web + Spring Data JPA (`pom.xml`)
- H2 runtime dependency; configured as in-memory DB (`src/main/resources/application.properties`)
- Tests: `spring-boot-starter-test` present; currently only context-load test (`src/test/.../ToDoApplicationTests.java`)
- Dockerfile exists for containerizing the app (`Dockerfile`)

### Key domains/modules

- Domain model: `Todo` entity (`src/main/java/com/sriram/my/todo/app/model/Todo.java`)
  - Fields: `id: Long`, `title: String`, `completed: Boolean` (default `false`)
- Data access: `TodoRepository extends JpaRepository<Todo, Long>` (`.../repository/TodoRepository.java`)
- Service layer: `TodoService` (`.../service/TodoService.java`)
  - `getAllTodos()`, `saveTodo(Todo)`, `deleteTodo(Long)`, `updateTodo(long)` (marks completed)
- Controller: `TodoController` (`.../controller/TodoController.java`)
  - `GET /api/todos` returns `List<Todo>`
  - `POST /api/todos` accepts `Todo` and returns saved `Todo`
  - `DELETE /api/todos/{id}` returns void
  - `PUT /api/todos/{id}/completed` returns void (service returns `Todo` but controller discards)

### Existing APIs/data flows

- Client → `TodoController` → `TodoService` → `TodoRepository` → H2 (in-memory)
- Entity is used directly as request/response payload (no DTOs currently).

### Deployment approach (if present)

- Container build appears supported via `Dockerfile` (exact runtime command not analyzed beyond file existence).
- No CI workflow files observed at repository root (not present in root listing).

## Jira Story Breakdown

> Stories provided by user message; repository evidence referenced where applicable.

### KAN-46 — Add filtered, paginated, and sortable Todo listing endpoint

- **Description (from story):** Add `GET /api/todos/search` supporting optional filters (`completed`, `q` for title substring, case-insensitive) plus pagination (`page`, `size`) and sorting (`sort`). Must not change existing `GET /api/todos` behavior.
- **Acceptance Criteria (from story):**
  - New endpoint exists, returns paginated result (`Page<Todo>` or DTO `{items, page metadata}`)
  - Filter by `completed` when provided
  - Filter by `q` on title contains, case-insensitive
  - Supports `page`, `size`, `sort` with defaults
  - Existing `GET /api/todos` unchanged
  - Tests cover filtering and pagination
- **Maps to modules:**
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
  - Model: `src/main/java/com/sriram/my/todo/app/model/Todo.java`

### KAN-47 — Add endpoint to update Todo title (edit Todo)

- **Description:** Add `PUT /api/todos/{id}` accepting body `{ "title": "New title" }`, update only title. Return updated Todo. 404 on unknown id. Validate title non-null/non-blank.
- **Acceptance Criteria:** as provided.
- **Maps to modules:** same as above.

### KAN-48 — Add due date and priority fields to Todos with new query endpoints for “due soon/overdue”

- **Description:** Add nullable `dueDate` (e.g., `LocalDate`) and `priority` enum `LOW|MEDIUM|HIGH` to `Todo`. Add endpoints:
  - `GET /api/todos/due/overdue`
  - `GET /api/todos/due/soon?days=7`
  Possibly exclude completed todos by default (story says “and excludes completed todos if specified in the endpoint contract”).
- **Acceptance Criteria:** as provided.
- **Maps to modules:**
  - Model: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
  - Repo/service/controller as above.
  - Persistence: H2 and JPA configuration in `src/main/resources/application.properties`.

### KAN-49 — Add bulk operations endpoint for completing and deleting multiple Todos

- **Description:** Add `POST /api/todos/bulk` with request `{ "operation": "complete"|"delete", "ids": [1,2,3] }`. Should process existing IDs and return summary `{processedIds, notFoundIds}`.
- **Acceptance Criteria:** as provided.
- **Maps to modules:** controller/service/repository.

### KAN-50 — Add OpenAPI/Swagger documentation endpoint for Todo API

- **Description:** Add SpringDoc OpenAPI exposing `/v3/api-docs` and Swagger UI (`/swagger-ui.html` or `/swagger-ui/index.html`). Add summaries/descriptions for endpoints. Docs should be enable/disable via config.
- **Acceptance Criteria:** as provided.
- **Maps to modules:**
  - Build deps: `pom.xml`
  - Controllers: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Config: likely `src/main/resources/application.properties`

## Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Preferred response shape for `GET /api/todos/search` (raw `Page<Todo>` vs custom DTO with `items` + metadata) | `TodoController.java` returns `List<Todo>` only; no DTO patterns in repo | Clients may prefer stable DTO; exposing `Page` may add Spring-specific fields | Use a small DTO in the plan (e.g., `TodoPageResponse`) to control contract; keep endpoint additive so no breakage | Review with API consumers; generate contract via Swagger once added |
| Sorting syntax expectations (`sort=title,asc`, multi-sort?) | No existing endpoints use pagination/sort | Misaligned query param parsing | Use Spring `Pageable` defaults to support standard `sort=field,dir` format; document in OpenAPI | Add integration tests verifying sort behavior |
| Error response format (404/400 structure) | No `@ControllerAdvice` present; `TodoService.updateTodo` throws `RuntimeException` | Inconsistent error payloads may confuse clients | For new endpoints, implement (in future code) consistent HTTP status codes; keep payload minimal (e.g., `{message}`) and do not change existing endpoints unless explicitly agreed | Verify current behavior with a curl/manual test; align after stakeholder agreement |
| Whether due-date endpoints should exclude completed todos by default | Story: “and excludes completed todos if specified in the endpoint contract” (ambiguous) | Users might expect completed excluded; including may surprise | Default to excluding completed todos **only for the new due endpoints**, controlled by an optional query param later if needed | Confirm expectation with product/stakeholders; add tests reflecting decided behavior |
| Date type/timezone for due date comparisons (LocalDate vs LocalDateTime) | No date/time fields exist today | Off-by-one/day boundary issues | Use `LocalDate` comparisons against server “today” (`LocalDate.now(ZoneId.systemDefault())`), keeping it simple and reversible | Add tests using fixed clock (if introduced) or document timezone behavior |
| Persistence/migration approach for new fields in H2 | H2 is in-memory; no Flyway/Liquibase in `pom.xml` | In prod DB, schema changes need migrations | Keep plan migration-agnostic: rely on JPA auto-ddl in dev; recommend adding migrations later if a real DB is used | Inspect runtime config for `spring.jpa.hibernate.ddl-auto` (not set); verify actual behavior in environment |
| Bulk operation semantics for partial failures | No bulk endpoint exists | Transactionality expectations | Make bulk operations transactional; return `processedIds` and `notFoundIds`; avoid failing entire request due to some missing IDs | Add tests for mixed IDs; verify product expectations |
| Swagger enable/disable mechanism | `application.properties` has no profiles/feature flags | Might unintentionally expose docs in prod | Plan to gate via `springdoc.api-docs.enabled`/`springdoc.swagger-ui.enabled` properties with defaults appropriate to environment | Validate with deployment standards; verify endpoints are disabled when configured |

## Implementation Plan (Story-by-Story)

### Estimation method

- **Story points (SP)** using a lightweight scale: **1 (tiny), 2 (small), 3 (medium), 5 (large)**.
- Estimates include design + tests but exclude unknown stakeholder decisions listed above.

---

## KAN-46 — Search/listing with filtering + pagination + sorting

### Objective

Provide an additive endpoint `GET /api/todos/search` that supports efficient querying by completion status and title keyword with pagination and sorting, without changing `GET /api/todos`.

### Proposed Approach

- Add a new controller method under `TodoController` mapped to `/api/todos/search`.
- Use Spring Data pagination:
  - Accept `page`, `size`, `sort` via `Pageable` (or map query params manually to a `PageRequest`).
- Implement filtering:
  - `completed` (Boolean) optional filter.
  - `q` optional filter on `title` substring, case-insensitive.
- Repository approach options (choose minimal complexity):
  1. Add derived query methods for combinations (may explode combinatorially).
  2. Add `JpaSpecificationExecutor<Todo>` to `TodoRepository` and build a `Specification` based on provided filters (recommended for composability).
  3. Use `@Query` with conditional clauses.

**Conservative decision:** plan for **`JpaSpecificationExecutor`** because it scales with additional filters (supports future fields like dueDate/priority).

### Impacted Areas

- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- Potential new package for specifications/DTOs (conceptual): `src/main/java/com/sriram/my/todo/app/...`

### Data model / API changes (conceptual only)

- **New endpoint:** `GET /api/todos/search`
- **Query params:**
  - `completed` (optional boolean)
  - `q` (optional string)
  - `page` (optional int, default 0)
  - `size` (optional int, default e.g., 20)
  - `sort` (optional, default e.g., `id,desc`)
- **Response:** Prefer a stable DTO, e.g.
  - `{ items: Todo[], page: { number, size, totalElements, totalPages, sort } }`

### UI/UX impacts

- None evidenced in repo (backend-only project).

### Integration points / external dependencies

- Spring Data JPA paging/sorting.

### Security / privacy / compliance considerations

- No auth present in repo; endpoints are currently open. Keep behavior unchanged.
- Input validation: cap `size` to a maximum to mitigate abuse (conceptual; implement later).

### Testing plan

- **Repository tests** (data layer): verify specifications/queries match expected records.
- **Integration tests** (controller/service):
  - Filter by `completed=true/false`.
  - Filter by `q` case-insensitive match.
  - Pagination returns expected page sizes and totals.
  - Sorting orders results as expected.
- Use in-memory H2 already configured.

### Rollout strategy

- Additive endpoint only; no change to existing endpoint behaviors.
- If concerned about performance/contract, gate behind a feature flag property (optional) that defaults to enabled in dev.

### Effort estimate

- **3 SP** (adds paging/specifications + tests).

### Definition of Done checklist

- [ ] `GET /api/todos/search` implemented and documented
- [ ] Defaults for page/size/sort documented
- [ ] Tests for `completed`, `q`, pagination/sort
- [ ] `GET /api/todos` behavior unchanged (verified by test)

---

## KAN-47 — Edit Todo title endpoint

### Objective

Enable title edits via `PUT /api/todos/{id}` with validation and correct status codes.

### Proposed Approach

- Add new controller method `PUT /api/todos/{id}`.
- Add a small request DTO (conceptual) e.g., `UpdateTodoRequest { title }` to avoid binding full entity.
- Service method:
  - Fetch by id.
  - Validate title non-null/non-blank.
  - Update title only.
  - Save and return updated Todo.
- Error handling:
  - If not found, return 404.
  - If invalid title, return 400.

### Impacted Areas

- `.../controller/TodoController.java`
- `.../service/TodoService.java`
- `.../repository/TodoRepository.java` (no change expected)

### Data model / API changes (conceptual only)

- **New endpoint:** `PUT /api/todos/{id}`
- **Request:** `{ "title": "..." }`
- **Response:** updated `Todo`

### UI/UX impacts

- None evidenced.

### Integration points / external dependencies

- None.

### Security / privacy / compliance considerations

- Validate input to avoid empty titles.

### Testing plan

- Integration test: update title and verify persisted change.
- Negative tests:
  - 404 when id not found.
  - 400 when title is null/blank.
- Regression: existing `PUT /api/todos/{id}/completed` still works.

### Rollout strategy

- Additive endpoint.

### Effort estimate

- **2 SP**.

### Definition of Done checklist

- [ ] Endpoint updates only title
- [ ] 404 for missing id, 400 for invalid title
- [ ] Tests added for success + failure cases
- [ ] No behavior changes to existing endpoints

---

## KAN-48 — Add dueDate + priority and due-soon/overdue endpoints

### Objective

Enhance Todos with optional scheduling metadata and provide focused endpoints to retrieve overdue and due-soon tasks.

### Proposed Approach

- Extend `Todo` entity with:
  - `dueDate` (nullable; `LocalDate`)
  - `priority` (nullable; enum `LOW|MEDIUM|HIGH`)
- Add endpoints:
  - `GET /api/todos/due/overdue`
  - `GET /api/todos/due/soon?days=7`
- Repository querying:
  - Add derived query methods or specifications to filter by dueDate ranges.
  - Reuse the specification approach introduced for KAN-46 if implemented first.
- Decide “completed exclusion” for these endpoints (see Unknowns table): default to excluding completed.

### Impacted Areas

- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `.../repository/TodoRepository.java`
- `.../service/TodoService.java`
- `.../controller/TodoController.java`

### Data model / API changes (conceptual only)

- **Entity:** Add columns `due_date` (date) and `priority` (string/ordinal—prefer string for stability, but confirm later).
- **New endpoints:**
  - `/api/todos/due/overdue`
  - `/api/todos/due/soon?days={int}` default 7
- **Response:** list of `Todo` (consistent with existing patterns).

### UI/UX impacts

- None evidenced.

### Integration points / external dependencies

- None beyond JPA/H2.

### Security / privacy / compliance considerations

- Be explicit about server-side “today” definition (timezone) in documentation.

### Testing plan

- Repository/service tests for date filtering:
  - Overdue: `dueDate < today`.
  - Due soon: `today <= dueDate <= today + days`.
  - Ensure null dueDate todos are excluded.
  - Ensure completed todos excluded per chosen contract.
- Backwards compatibility test: create todo without dueDate/priority still persists.

### Rollout strategy

- Additive fields: nullable so existing records unaffected.
- If a non-H2 DB is introduced later, add migration plan (out of scope now; noted).

### Effort estimate

- **5 SP** (entity change + querying + edge cases + tests).

### Definition of Done checklist

- [ ] `Todo` supports nullable dueDate and priority
- [ ] New due endpoints return correct sets
- [ ] Existing create/list endpoints continue to work without new fields
- [ ] Tests cover overdue/soon and compatibility

---

## KAN-49 — Bulk complete/delete endpoint

### Objective

Enable completing/deleting multiple todos in one request with transactional behavior and clear feedback.

### Proposed Approach

- Add new endpoint `POST /api/todos/bulk`.
- Use a request DTO (conceptual):
  - `operation`: enum/string (`complete` | `delete`)
  - `ids`: list of longs
- Service implementation (conceptual):
  - Load all existing todos for the given IDs.
  - Determine `notFoundIds` by set difference.
  - If `complete`: mark those entities completed and save all.
  - If `delete`: delete all existing entities by id.
  - Wrap in a transaction to reduce partial updates.
- Response DTO (conceptual): `{ processedIds: [], notFoundIds: [] }`.

### Impacted Areas

- `.../controller/TodoController.java`
- `.../service/TodoService.java`
- `.../repository/TodoRepository.java`

### Data model / API changes (conceptual only)

- **New endpoint:** `POST /api/todos/bulk`
- **Request:** `{ "operation": "complete", "ids": [1,2,3] }`
- **Response:** summary object.

### UI/UX impacts

- None evidenced.

### Integration points / external dependencies

- None.

### Security / privacy / compliance considerations

- Validate payload sizes (limit number of IDs) to avoid abuse.
- Validate operation value; return 400 for unknown operation.

### Testing plan

- Integration tests:
  - Complete operation with all IDs existing.
  - Delete operation with all IDs existing.
  - Mixed existing/non-existing IDs: ensure summary lists notFound correctly and processed are applied.
  - Invalid operation returns 400.

### Rollout strategy

- Additive endpoint.

### Effort estimate

- **3 SP**.

### Definition of Done checklist

- [ ] Bulk endpoint supports complete + delete
- [ ] Transactional behavior documented
- [ ] Response summary correct
- [ ] Tests for mixed IDs and invalid operations

---

## KAN-50 — OpenAPI/Swagger documentation

### Objective

Publish OpenAPI spec and Swagger UI for faster onboarding and contract visibility; make docs configurable (enable/disable).

### Proposed Approach

- Add SpringDoc dependency (conceptual change to `pom.xml` in future implementation).
- Add minimal OpenAPI configuration:
  - Expose `/v3/api-docs`
  - Expose Swagger UI (`/swagger-ui.html` or `/swagger-ui/index.html` depending on SpringDoc version)
- Document controller operations with annotations (e.g., `@Operation`, `@Parameter`) as needed.
- Add config toggle via `application.properties` (conceptual):
  - `springdoc.api-docs.enabled=true/false`
  - `springdoc.swagger-ui.enabled=true/false`

### Impacted Areas

- `pom.xml`
- `src/main/resources/application.properties`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`

### Data model / API changes (conceptual only)

- No API behavior changes; documentation only.

### UI/UX impacts

- Adds Swagger UI web pages for API exploration.

### Integration points / external dependencies

- Adds SpringDoc OpenAPI library.

### Security / privacy / compliance considerations

- Docs can reveal endpoints and schemas; ensure it can be disabled for production if required.

### Testing plan

- Smoke test in integration suite:
  - `GET /v3/api-docs` returns 200 when enabled.
  - Swagger UI endpoint returns 200 when enabled.
  - When disabled via property/profile, endpoints return 404 or 403 (depending on config).

### Rollout strategy

- Ship enabled by default in dev.
- Provide a clear property to disable in production.

### Effort estimate

- **2 SP**.

### Definition of Done checklist

- [ ] OpenAPI spec endpoint accessible when enabled
- [ ] Swagger UI accessible when enabled
- [ ] Endpoints correctly represented
- [ ] Config toggle documented and verified

## Milestones & Sequencing

1. **Milestone 1: Query foundations (KAN-46)**
   - Introduces paging/sorting patterns and (optionally) specifications that can be reused.
2. **Milestone 2: CRUD completeness (KAN-47)**
   - Low dependency, improves usability.
3. **Milestone 3: Bulk workflows (KAN-49)**
   - Independent but benefits from consistent error handling patterns.
4. **Milestone 4: Scheduling features (KAN-48)**
   - Depends on entity changes and benefits from specification/query groundwork.
5. **Milestone 5: Documentation (KAN-50)**
   - Can be done anytime; best after endpoints are stabilized to document final contract.

## Risks & Mitigations

- **Risk: Inconsistent error handling across endpoints** due to current `RuntimeException` usage.
  - *Mitigation:* Introduce a global exception handler for new endpoints (and optionally align existing ones without changing status codes unexpectedly).
- **Risk: Exposing entity directly** may cause accidental contract changes when adding fields (dueDate/priority).
  - *Mitigation:* Keep new fields nullable; consider DTOs for new endpoints if contract stability is a concern.
- **Risk: Pagination defaults and maximums** not defined can lead to large queries.
  - *Mitigation:* Define default `size` and enforce max size.
- **Risk: Date comparisons/timezone ambiguity** for overdue/soon.
  - *Mitigation:* Use `LocalDate` and document server timezone; add deterministic tests.
- **Risk: Swagger exposure in prod**.
  - *Mitigation:* Config toggle and environment-specific defaults.

## QA / Validation Strategy

- Use local H2 in-memory DB for automated tests.
- Add test data setup per test class: create several todos with varying titles, completed flags, due dates, and priorities.
- Smoke checks (manual or automated):
  - Existing endpoints still function: create → list → mark completed → delete.
  - New endpoints return expected status codes and payload shapes.

## Release / Deployment Notes

- No CI pipeline identified in repo; rely on Maven build:
  - `./mvnw test` (tests)
  - `./mvnw package` (artifact)
- Docker-based deployment likely uses the `Dockerfile`; ensure any new dependencies (SpringDoc) are included in the built jar.
- Consider adding minimal observability later (not present in repo): request logs, error logs.

## Open Decisions

- Finalize `GET /api/todos/search` response contract (Page vs DTO) with API consumers.
- Confirm due endpoints should exclude completed todos by default.
- Decide whether to standardize error handling for existing endpoints (currently inconsistent) or only for newly added endpoints.
- Decide whether `priority` is stored as string vs ordinal for long-term stability.
