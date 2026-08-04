# Implementation Plan for Jira Stories (KAN-86 to KAN-90)
**Date:** 2026-08-04

## 1. Executive Summary
- The repository is a small Spring Boot 3.4.1 REST API providing basic Todo CRUD using Spring Web + Spring Data JPA with an in-memory H2 database.
- Jira stories KAN-86..KAN-90 add *additive* capabilities: richer Todo fields (due date, priority), list filtering/sorting, partial updates, bulk operations, stats endpoint, and OpenAPI documentation.
- The plan preserves backwards compatibility: existing endpoints and payloads continue to work unchanged; new behavior is introduced via optional fields and new endpoints.
- Data changes should be introduced conservatively (nullable columns) and kept optional to avoid breaking existing clients.
- Filtering/sorting should build on Spring Data’s existing patterns (repository query methods / `JpaSpecificationExecutor` / `Sort`) with minimal churn.
- Error handling should be normalized (404 for missing Todo on PATCH; consistent responses for bulk ops) without altering legacy endpoints’ semantics.
- Testing should expand beyond the existing context-load test to cover controller/service behavior, repository queries, and end-to-end request flows.
- Rollout should be incremental: implement model changes + list query parameters first, then PATCH, then bulk and stats, then Swagger docs.

## 2. Current State Summary

### Repo structure
- Root
  - `pom.xml` (Maven build)
  - `Dockerfile` (containerization)
  - `src/main/java/...` (Spring Boot application)
  - `src/main/resources/application.properties` (H2 config)
  - `src/test/java/...` (tests)

Key Java packages (as evidenced):
- `src/main/java/com/sriram/my/ToDoApplication.java` (Spring Boot entry point)
- `src/main/java/com/sriram/my/todo/app/`
  - `controller/TodoController.java`
  - `model/Todo.java`
  - `repository/TodoRepository.java`
  - `service/TodoService.java`

### Runtime/stack, frameworks, tooling (as evidenced)
- Java 17 (`pom.xml` -> `<java.version>17</java.version>`)
- Spring Boot 3.4.1 (`pom.xml` parent)
- Spring Web (`spring-boot-starter-web`)
- Spring Data JPA (`spring-boot-starter-data-jpa`)
- H2 Database (runtime dependency) + console enabled (`application.properties`)
- Testing: Spring Boot Starter Test (`spring-boot-starter-test`)
- Containerization: `Dockerfile` present (exact build/run steps not inspected beyond existence)

### Key domains/modules
- **Todo domain**: `Todo` JPA entity with fields `id`, `title`, `completed`.
  - `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- **API layer**: `TodoController` exposes REST endpoints under `/api/todos`.
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- **Service layer**: `TodoService` acts as thin orchestration over repository.
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- **Data layer**: `TodoRepository` extends `JpaRepository<Todo, Long>`.
  - `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

### Existing APIs/data flows (if present)
From `TodoController.java`:
- `GET /api/todos` → `TodoService.getAllTodos()` → `TodoRepository.findAll()`
- `POST /api/todos` (body is `Todo`) → `TodoService.saveTodo(todo)` → `TodoRepository.save(todo)`
- `DELETE /api/todos/{id}` → `TodoService.deleteTodo(id)` → `TodoRepository.deleteById(id)`
- `PUT /api/todos/{id}/completed` → `TodoService.updateTodo(id)` → `findById` then `completed=true` then save

### Deployment approach (if present)
- A `Dockerfile` exists at repo root, indicating container deployment is supported.
- No CI workflows were identified during analysis (no `.github/workflows` in root listing).

## 3. Jira Story Breakdown

> Source: user-provided story text and references.

### KAN-86 — Add due date + priority fields to Todos with filtering and sorting API
- **Description (summary):** Extend `Todo` to include optional `dueDate` and `priority`. Add optional query parameters to existing `GET /api/todos` for filtering (e.g., by completed) and sorting (dueDate/priority). No-params behavior must remain identical.
- **Acceptance Criteria (provided):**
  - No query params → same results as before (all todos) with new nullable fields.
  - Todo supports optional `dueDate` and `priority`.
  - `GET /api/todos?completed=true|false` filters.
  - `sort=dueDate,asc|desc` and/or `sort=priority,asc|desc` sorts.
  - POST `/api/todos` continues to accept old payloads.
  - Repository/service supports filtering/sorting without breaking existing methods.
- **Maps to modules (evidence):**
  - Entity: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
  - Controller list endpoint: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java` (`@GetMapping`)
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

### KAN-87 — Add partial update endpoint for Todo title and completion state (PATCH)
- **Description (summary):** Add `PATCH /api/todos/{id}` to update `title` and/or set `completed` to true/false. Must not change existing `PUT /api/todos/{id}/completed` behavior.
- **Acceptance Criteria (provided):**
  - Accept JSON with optional `title`, `completed`.
  - Only provided fields update.
  - 404 if id not found.
  - Existing endpoints unchanged.
- **Maps to modules (evidence):**
  - Controller: `TodoController.java`
  - Service: `TodoService.java` (currently has only `updateTodo(id)` which sets completed true)
  - Entity: `Todo.java`

### KAN-88 — Add bulk operations endpoints for completing and deleting multiple Todos
- **Description (summary):** Add `POST /api/todos/bulk/complete` and `POST /api/todos/bulk/delete` taking `{ "ids": [...] }`. Return summary including processed count and notFound ids. Empty list should be no-op and still valid.
- **Acceptance Criteria (provided):** as above.
- **Maps to modules (evidence):**
  - Controller: `TodoController.java`
  - Service: `TodoService.java`
  - Repository: `TodoRepository.java`

### KAN-89 — Add lightweight stats endpoint for Todo completion and overdue counts
- **Description (summary):** Add `GET /api/todos/stats` returning totals: totalTodos, completedTodos, openTodos; additionally overdueTodos and dueSoonTodos if due dates exist.
- **Acceptance Criteria (provided):**
  - Stats reflect persisted DB data.
  - Existing endpoints unchanged.
- **Maps to modules (evidence):**
  - Controller: `TodoController.java`
  - Service: `TodoService.java`
  - Repository: `TodoRepository.java`
  - Depends conceptually on due dates from KAN-86.

### KAN-90 — Add OpenAPI/Swagger documentation for Todo APIs
- **Description (summary):** Add OpenAPI documentation and Swagger UI. Document existing and newly added endpoints.
- **Acceptance Criteria (provided):**
  - Swagger UI accessible at typical path.
  - `/v3/api-docs` available.
  - Documentation accurate; no endpoint behavior changes.
- **Maps to modules (evidence):**
  - Build config: `pom.xml`
  - Controller: `TodoController.java`

## 4. Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Exact type/format for `dueDate` (date vs datetime; timezone) | `Todo.java` currently has no date fields; no DTOs or JSON config found; `application.properties` has no Jackson settings | Mismatched client expectations; incorrect overdue computation | Use a single field `dueDate` as **nullable** and treat it conceptually as a *date* (not time) for stats/filtering; implement in a way that can be switched to datetime later without breaking JSON (e.g., accept ISO-8601) | Stakeholder/API consumer review; contract tests for serialization format |
| Representation for `priority` (enum vs numeric; ordering) | No existing priority concept in repo | Sorting semantics could differ; docs might mislead | Define a **small enum** conceptually (LOW/MEDIUM/HIGH) for readability; store as nullable; implement sorting consistent with enum order. Keep it easy to migrate to numeric later | Product review; confirm with client team; add tests around sort order |
| Which additional filters besides `completed` are required (e.g., due window) | Story text mentions “due window” examples but AC only mandates completed + sort | Over-scoping; risk of extra API surface | Implement only **AC-mandated** filters: `completed` plus sorting. Keep structure open for future due-window filters (e.g., `dueBefore`, `dueAfter`) | Re-check Jira story details during grooming; add follow-up story if needed |
| Error response shape for PATCH 404 and bulk endpoints | Existing controller methods return void or entity; no global exception handler found | Inconsistent API responses; client handling complexity | Use Spring’s standard `ResponseEntity` patterns conceptually; for 404 return HTTP 404 with minimal body (or default error). Keep existing endpoints unchanged even if they currently throw generic `RuntimeException` | Run API smoke tests; align with any existing client expectations |
| Bulk semantics: atomic vs best-effort | No transactional/bulk patterns in repo | Partial updates/deletes could surprise users | Choose **best-effort** processing with a response listing notFound IDs; wrap in a transaction only if easy and if consistent with current simplicity | Validate with stakeholders; add integration tests for partial notFound cases |
| Stats “dueSoon” window value and configurability | Story suggests example 7 days but not mandated | Wrong default window | Default to **7 days** but make it **configurable via application property** conceptually; return dueSoon based on dueDate in that window | Confirm expected default; document in OpenAPI |
| Persistence/migrations strategy for new columns | No Flyway/Liquibase in `pom.xml`; using H2 in-memory | In real DB, schema changes might not exist | Rely on Hibernate auto DDL in dev; in plan, recommend introducing a migration tool later if production DB exists | Inspect deployment environment; decide on Flyway/Liquibase adoption |
| Swagger/OpenAPI library choice | `pom.xml` has no OpenAPI deps | Could conflict with Spring Boot version | Use `springdoc-openapi-starter-webmvc-ui` (common for Spring Boot 3). Add in plan only | Validate by running app locally; check dependency compatibility |

## 5. Implementation Plan (Story-by-Story)

### Sizing method
- **T-shirt sizes** used for effort:
  - **XS**: < 0.5 day
  - **S**: 0.5–1.5 days
  - **M**: 2–4 days
  - **L**: 1–2 weeks
  - **XL**: > 2 weeks

---

### KAN-86 — Due date + priority fields; filtering/sorting on `GET /api/todos`

**Objective**
- Extend Todo data model with optional `dueDate` and `priority` and add optional query params to `GET /api/todos` for filtering by `completed` and sorting by dueDate/priority while preserving current behavior when no params are provided.

**Proposed Approach**
- Data model:
  - Add nullable `dueDate` and `priority` to the `Todo` entity.
  - Keep default behavior for `completed` unchanged.
- API:
  - Update controller `getAllTodos()` to accept optional `completed` and `sort` parameters.
  - Preserve no-param flow to call existing `TodoService.getAllTodos()` semantics.
- Service/repository:
  - Introduce a new service method (conceptually) that accepts optional filter + `Sort`/`Pageable`.
  - Use Spring Data mechanisms to avoid custom SQL.
    - Option A (minimal): Use repository `findAll(Sort sort)` and `findByCompleted(Boolean completed, Sort sort)`.
    - Option B (more flexible): Add `JpaSpecificationExecutor<Todo>` and build specifications.
  - Choose **Option A** initially (lowest change footprint) unless additional filters are added.

**Impacted Areas (file path hints)**
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

**Data model / API changes (conceptual only)**
- `Todo` adds:
  - `dueDate` (nullable; ISO-8601 in JSON)
  - `priority` (nullable; enum concept LOW/MEDIUM/HIGH)
- `GET /api/todos` new optional query params:
  - `completed=true|false`
  - `sort=dueDate,asc|desc` and/or `sort=priority,asc|desc` (Spring-style multi-sort)

**UI/UX impacts**
- None evidenced in repo (no frontend). If a UI exists externally, it can start sending new fields and query params.

**Integration points / external dependencies**
- None beyond H2/JPA.

**Security / privacy / compliance considerations**
- No auth layer exists in repo; all endpoints appear public.
- Ensure new fields do not expose sensitive information (they don’t, by nature).

**Testing plan**
- Unit:
  - Service tests for new filter/sort logic.
- Integration (Spring Boot test with H2):
  - Persist multiple todos with various due dates/priorities/completed states.
  - Verify:
    - `GET /api/todos` no params returns all.
    - `completed=true` filters.
    - sort by dueDate asc/desc.
    - sort by priority asc/desc.
- Regression:
  - POST with legacy payload `{ "title": "x" }` still works.

**Rollout strategy**
- Backwards compatible schema: nullable columns.
- Keep old request bodies valid; avoid making new fields required.
- If concerned about clients depending on exact JSON fields, confirm that adding new nullable fields is acceptable (typically additive).

**Effort estimate**: **M**

**Definition of Done checklist**
- [ ] `Todo` entity includes nullable `dueDate` and `priority`.
- [ ] `GET /api/todos` supports `completed` filtering and sorting by dueDate/priority.
- [ ] No-parameter behavior matches current behavior.
- [ ] Tests cover filtering/sorting and regression for old payloads.

---

### KAN-87 — PATCH endpoint for partial update of title/completed

**Objective**
- Add `PATCH /api/todos/{id}` to update `title` and/or `completed` (including setting completed back to false), without changing existing completion endpoint.

**Proposed Approach**
- Controller:
  - Add a `@PatchMapping("/{id}")` method returning `ResponseEntity<Todo>` (conceptually) for updated resource.
  - Accept a request body type representing optional fields.
    - Conservative: introduce a small request DTO (e.g., `TodoPatchRequest`) rather than reusing entity to avoid unintended updates (conceptual; actual class name TBD).
- Service:
  - Add a method like `patchTodo(Long id, Optional<String> title, Optional<Boolean> completed, ...)`.
  - Fetch existing Todo, update only provided fields, save.
- Error handling:
  - If not found, return 404.

**Impacted Areas**
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- Potentially new DTO package (not present today; decision documented as conceptual)

**Data model / API changes (conceptual only)**
- New endpoint: `PATCH /api/todos/{id}`
- Request body: JSON with optional fields `title`, `completed` (and optionally future fields).

**UI/UX impacts**
- None in-repo.

**Integration points / external dependencies**
- None.

**Security / privacy / compliance considerations**
- Validate input:
  - Title should not be null/blank if provided (exact validation rules not present today → keep minimal).

**Testing plan**
- Integration tests:
  - Patch title only → completed unchanged.
  - Patch completed only → can set true then false.
  - Patch both.
  - Patch non-existent id → 404.
- Regression:
  - `PUT /api/todos/{id}/completed` still sets completed true.

**Rollout strategy**
- Purely additive endpoint; safe rollout.

**Effort estimate**: **S–M**

**Definition of Done checklist**
- [ ] PATCH endpoint implemented and documented.
- [ ] 404 behavior for missing id verified.
- [ ] Existing endpoints unchanged.
- [ ] Tests cover partial update semantics.

---

### KAN-88 — Bulk complete and bulk delete endpoints

**Objective**
- Add endpoints to complete/delete multiple todos in one request with a summary response.

**Proposed Approach**
- API:
  - `POST /api/todos/bulk/complete` with body `{ "ids": [..] }`
  - `POST /api/todos/bulk/delete` with body `{ "ids": [..] }`
- Service:
  - For each operation:
    - If ids empty/null → return 0 processed, empty notFound.
    - Fetch all found entities by ids (`findAllById`).
    - Determine notFound by set difference.
    - Complete: set completed true and save all.
    - Delete: delete all found entities.
- Response:
  - Return JSON summary: `processedCount`, `notFoundIds`.

**Impacted Areas**
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (may not require changes)

**Data model / API changes (conceptual only)**
- New request DTO: `BulkIdsRequest { ids: Long[] }` (conceptual)
- New response DTO: `BulkOperationResult { processedCount, notFoundIds }` (conceptual)

**UI/UX impacts**
- None in-repo.

**Integration points / external dependencies**
- None.

**Security / privacy / compliance considerations**
- Limit risk of overly large payloads (optional): enforce max ids size (not specified; keep minimal and document as potential hardening).

**Testing plan**
- Integration tests for:
  - Mix of existing + missing ids → correct processed + notFound.
  - Empty list → no-op.
  - For complete: verify all found todos have `completed=true`.
  - For delete: verify todos removed.

**Rollout strategy**
- Additive endpoints.
- If concerned about bulk performance, implement iteratively and add basic metrics/logging later (not currently in repo).

**Effort estimate**: **M**

**Definition of Done checklist**
- [ ] Bulk endpoints exist and accept `{ids:[...]}`.
- [ ] Summary response includes processed count + notFound ids.
- [ ] Empty list handled.
- [ ] Tests cover edge cases.

---

### KAN-89 — Todo stats endpoint

**Objective**
- Provide server-side aggregated metrics for todo completion and (if dueDate exists) overdue/dueSoon counts.

**Proposed Approach**
- Endpoint: `GET /api/todos/stats`
- Implementation approach options:
  - Option A: repository count queries (`count()`, `countByCompletedTrue`, etc.).
  - Option B: fetch all and compute in memory (rejected by AC: must reflect DB and avoid approximation; also less efficient).
  - Choose **Option A**.
- Overdue/dueSoon:
  - Define “openTodos” as `completed=false`.
  - Overdue: open todos where `dueDate < today`.
  - DueSoon: open todos where `today <= dueDate <= today + soonWindowDays`.
  - soonWindowDays default 7; configurable via property.

**Impacted Areas**
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

**Data model / API changes (conceptual only)**
- New endpoint response JSON:
  - `totalTodos`, `completedTodos`, `openTodos`
  - optionally: `overdueTodos`, `dueSoonTodos`

**UI/UX impacts**
- None in-repo.

**Integration points / external dependencies**
- Depends on dueDate field from KAN-86 for overdue/dueSoon.

**Security / privacy / compliance considerations**
- No sensitive data.

**Testing plan**
- Integration tests:
  - Create todos with completed/open and due dates in past/future.
  - Validate counts exactly.
  - Validate behavior when no due dates exist (counts should still return totals; overdue/dueSoon either omitted or present as 0 — see Unknowns & Decisions).

**Rollout strategy**
- Additive endpoint; safe.

**Effort estimate**: **S–M**

**Definition of Done checklist**
- [ ] `/api/todos/stats` returns required counts.
- [ ] Overdue/dueSoon computed based on persisted data.
- [ ] Tests validate counts.

---

### KAN-90 — OpenAPI/Swagger documentation

**Objective**
- Provide interactive Swagger UI and OpenAPI spec for existing + new Todo endpoints.

**Proposed Approach**
- Add SpringDoc dependency compatible with Spring Boot 3:
  - `org.springdoc:springdoc-openapi-starter-webmvc-ui`
- Ensure endpoints are discovered automatically.
- Add minimal annotations to controller/models only if needed for clarity (avoid behavior changes).
- Provide example request/response bodies.

**Impacted Areas**
- `pom.xml` (dependency) — noted in story references.
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`

**Data model / API changes (conceptual only)**
- None; documentation only.

**UI/UX impacts**
- Swagger UI available at `/swagger-ui/index.html` (typical for SpringDoc).

**Integration points / external dependencies**
- Adds a third-party library dependency.

**Security / privacy / compliance considerations**
- Swagger UI in production can expose API surface.
  - Conservative approach: enable Swagger in non-prod profiles only (unknown environment; keep as configurable).

**Testing plan**
- Smoke test:
  - App starts and `/v3/api-docs` returns JSON.
  - Swagger UI loads.

**Rollout strategy**
- Add behind profile/property toggle if production exposure is a concern.

**Effort estimate**: **S**

**Definition of Done checklist**
- [ ] Swagger UI reachable.
- [ ] OpenAPI JSON available.
- [ ] All endpoints documented.
- [ ] No API behavior changes.

## 6. Milestones & Sequencing

1. **Milestone 1: Data model + list endpoint enhancements (KAN-86)**
   - Rationale: unlocks dueDate/priority foundation for stats and sorting.
2. **Milestone 2: Edit workflows (KAN-87)**
   - Rationale: PATCH complements new fields and improves usability.
3. **Milestone 3: Productivity features (KAN-88)**
   - Rationale: bulk operations benefit from stable entity + edit semantics.
4. **Milestone 4: Reporting (KAN-89)**
   - Rationale: depends on dueDate and benefits from completed/open semantics.
5. **Milestone 5: Documentation (KAN-90)**
   - Rationale: best done after endpoints stabilize to avoid churn.

## 7. Risks & Mitigations
- **Schema evolution risk** (new columns): mitigate by making fields nullable and keeping request bodies backwards compatible.
- **Ambiguity in dueDate/priority semantics**: mitigate by documenting unknowns, choosing conservative defaults, and validating with stakeholders.
- **Inconsistent error handling**: mitigate by using `ResponseEntity` for new endpoints and adding focused tests.
- **Bulk performance/transactionality**: mitigate by best-effort approach and clear response; add transaction boundary only if needed.
- **Swagger exposure in production**: mitigate by profile/property gating.

## 8. QA / Validation Strategy
- **Local dev validation**:
  - Run application with Maven (`./mvnw spring-boot:run`) and test endpoints via curl/Postman.
  - Use H2 console enabled (`spring.h2.console.enabled=true`) to verify persisted rows.
- **Test data needs**:
  - Seed a small set of todos with mixed completed statuses and due dates (past/today/future) to validate filtering, sorting, stats.
- **Smoke checks**:
  - GET/POST/DELETE/PUT existing endpoints still behave as before.
  - New endpoints return expected status codes and payload shapes.

## 9. Release / Deployment Notes
- **CI/CD impact**: none identified in repo; if CI exists externally, ensure tests run on PR.
- **Observability**: no logging/metrics framework configured beyond defaults; rely on Spring Boot logs for initial rollout.
- **Docker**: if Docker image is built in pipeline, ensure added dependencies (KAN-90) are included via Maven build.

## 10. Open Decisions
- Confirm `dueDate` as date vs datetime and expected timezone handling.
- Confirm `priority` representation and ordering (enum vs numeric).
- Confirm whether stats should omit overdue/dueSoon when dueDate is absent vs return 0.
- Confirm desired error response body format for PATCH 404 and bulk operations.
- Confirm whether Swagger UI should be enabled in production or gated by profile/property.
