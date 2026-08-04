# Implementation Plan for KAN-76 to KAN-80 (Todo API Enhancements)

**Date:** 2026-08-04

## 1. Executive Summary

- The repository is a small Spring Boot (3.4.x) REST API for a Todo domain backed by Spring Data JPA and an in-memory H2 database.
- The Jira stories (KAN-76..KAN-80) are additive API enhancements: due dates + time-based filters, list filtering/search, PATCH update, bulk operations, and audit timestamps.
- The plan prioritizes backwards compatibility: existing endpoints and request/response shapes must keep working for clients that do not send new fields/params.
- Changes are expected to be localized to the `Todo` entity, its repository/service, and the `TodoController`.
- Because persistence is currently `jdbc:h2:mem:testdb`, schema evolution risk is low in dev, but the plan includes a conservative approach in case a persistent DB is introduced later.
- Testing needs expansion: current tests only validate application context loads; story work should add repository/service/controller integration tests.
- No authentication/authorization is present; security considerations focus on input validation and predictable error handling.
- Delivery should be staged: introduce model changes and list filtering first, then new endpoints (overdue/due-soon), then PATCH, then bulk ops, then timestamps.

## 2. Current State Summary

### Repo structure (evidence)

- Root
  - `pom.xml` (Spring Boot + JPA + Web + H2)
  - `Dockerfile`
  - Maven wrapper: `mvnw`, `mvnw.cmd`
  - `src/main/java/...` application code
  - `src/test/java/...` tests

Key Java packages:

- Main app entrypoint: `src/main/java/com/sriram/my/ToDoApplication.java`
- Todo feature:
  - Model: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

### Runtime/stack, frameworks, tooling (evidence)

- Java 17 (`pom.xml`)
- Spring Boot 3.4.1 (`pom.xml`)
- Spring Web (REST controllers) (`pom.xml`)
- Spring Data JPA (`pom.xml`)
- H2 Database runtime dependency (`pom.xml`)
- Tests: `spring-boot-starter-test` (`pom.xml`)
- Configuration: `src/main/resources/application.properties` uses in-memory H2: `jdbc:h2:mem:testdb`

### Key domains/modules

- Single domain: Todo
  - Fields today: `id: Long`, `title: String`, `completed: Boolean` (default `false`) (`Todo.java`)

### Existing APIs / data flows (evidence)

- `GET /api/todos` → returns all todos (`TodoController#getAllTodos` → `TodoService#getAllTodos` → `TodoRepository#findAll`)
- `POST /api/todos` → persists a Todo (request body is `Todo`) (`TodoController#createTodo` → `TodoService#saveTodo`)
- `DELETE /api/todos/{id}` → deletes by id (`TodoController#deleteTodo` → `TodoService#deleteTodo`)
- `PUT /api/todos/{id}/completed` → marks completed = true (`TodoController#updateTodo` → `TodoService#updateTodo`)

Observations:

- Controller methods currently return `void` for delete and completion update, despite service returning `Todo` on update.
- Error handling is currently `RuntimeException("Todo not found...")` from service; no explicit `@ControllerAdvice` exists.

### Deployment approach (evidence)

- `Dockerfile` exists (containerization). No CI workflow files found in root listing.

## 3. Jira Story Breakdown

> Jira story details come from the provided story text in the chat context (KAN-76..KAN-80). The plan maps each story to existing modules by file path.

### KAN-76 — Add Todo due dates and overdue filtering endpoints (optional field)

**Description (provided):** Add optional `dueDate` to `Todo` and add `GET /api/todos/overdue` and `GET /api/todos/due-soon?...` endpoints. Existing endpoints must behave as-is when `dueDate` omitted.

**Acceptance Criteria (provided):**

- `dueDate` nullable persisted via JPA.
- `/overdue` returns `completed=false` and `dueDate < now`.
- `/due-soon` returns `completed=false` and `dueDate within window`.
- Todos without `dueDate` excluded.
- Existing endpoint behavior unchanged.
- Basic tests cover logic.

**Likely impacted components:**

- `Todo.java` (add field)
- `TodoRepository.java` (new query methods)
- `TodoService.java` (new service methods)
- `TodoController.java` (new endpoints)

### KAN-77 — Add Todo search and status filtering to list endpoint (non-breaking query params)

**Description (provided):** Extend `GET /api/todos` with optional `completed=true|false` and `q=<text>` (title contains, case-insensitive). Default behavior unchanged.

**Acceptance Criteria (provided):**

- No params → same as today.
- `completed` filter and `q` filter work alone and combined.
- Other endpoints unchanged.

**Likely impacted components:**

- `TodoController.java` (add `@RequestParam`)
- `TodoService.java` (new list method accepting filters)
- `TodoRepository.java` (new query methods)

### KAN-78 — Add partial update endpoint for Todo title (PATCH)

**Description (provided):** Add `PATCH /api/todos/{id}` to update title (and optionally dueDate if exists), preserving existing completion endpoint semantics.

**Acceptance Criteria (provided):**

- PATCH accepts JSON with optional fields.
- Only provided fields change.
- 404-style response if id not found.

**Likely impacted components:**

- `TodoController.java` (add PATCH mapping)
- `TodoService.java` (partial update logic)

### KAN-79 — Add bulk-complete and bulk-delete operations for Todos

**Description (provided):** Add

- `POST /api/todos/bulk-complete` body `{ "ids": [1,2,3] }`
- `POST /api/todos/bulk-delete` body `{ "ids": [1,2,3] }`

Return summary including requestedCount, updated/deletedCount, notFoundIds.

**Acceptance Criteria (provided):**

- Existing ids processed; missing ids reported.
- Empty ids list is no-op.

**Likely impacted components:**

- `TodoController.java` (new endpoints)
- `TodoService.java` (batch logic)
- `TodoRepository.java` (batch operations; potentially `findAllById`)

### KAN-80 — Add creation and completion timestamps to Todo (createdAt, completedAt)

**Description (provided):** Add optional fields `createdAt` (auto set on insert) and `completedAt` (set when completed endpoint called, if not already set).

**Acceptance Criteria (provided):**

- createdAt auto populated.
- completedAt set on completion.
- Existing clients unaffected.
- Pre-existing todos may have null timestamps.

**Likely impacted components:**

- `Todo.java` (new fields + JPA lifecycle annotations)
- `TodoService.java` (completion logic)

## 4. Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Time granularity for `dueDate` (date vs datetime) and query param window (`hours` vs `days`) | Story text mentions `LocalDate` or `LocalDateTime`; no existing date handling in repo (`Todo.java`) | API contract mismatch; client confusion | Use `LocalDateTime` for `dueDate` and `hours` window for `due-soon` in plan because story suggests time window and comparisons to "now"; keep parameter name configurable in controller and document | Review stakeholder preference; confirm via API consumer feedback or update Jira AC |
| Error response shape for 404 (PATCH not found) and other failures | No `@ControllerAdvice` found; service throws `RuntimeException` (`TodoService.java`) | Inconsistent responses; tests may fail | Prefer standard Spring `ResponseStatusException(HttpStatus.NOT_FOUND, ...)` in service/controller for new endpoints only, leaving existing behavior unless explicitly changed | Add contract tests; inspect actual current HTTP status returned for missing IDs |
| Whether the system uses persistent DB environments beyond in-memory H2 | `application.properties` uses `jdbc:h2:mem:testdb` only | Schema evolution/migrations might be required later | Plan for additive nullable columns only; avoid hard migration requirement; if production DB exists, consider Flyway/Liquibase later | Confirm deployment env; check ops docs/README if added later |
| API response payload expectations for bulk endpoints | No DTO patterns exist; controller returns entity/void today (`TodoController.java`) | Hard to satisfy AC "summary" without new DTO | Introduce dedicated response DTO for bulk endpoints only; keep existing endpoints unchanged | Validate with consumer; add integration test asserting response keys |
| JSON serialization format for timestamps/dueDate | No Jackson configuration found | Client parsing issues | Use Spring Boot default Jackson ISO-8601 serialization; document in plan; avoid custom format unless required | Run a sample request in QA env; verify produced JSON |
| Whether PATCH should allow updating `completed` | Story says start with `title` and optional `dueDate` | Security/data integrity risk if allowed | Do not allow patching `completed` to preserve existing semantics and avoid conflicts with completion endpoint | Stakeholder review; add negative test |

## 5. Implementation Plan (Story-by-Story)

### Estimation method

- **Story Points (SP):**
  - 1 SP = small change within one module + simple tests
  - 3 SP = multi-layer change (controller+service+repo) + tests
  - 5 SP = multi-endpoint change + DTOs + additional test coverage

---

### KAN-77 (List filtering/search) — Implementation Plan

**Objective**

Add non-breaking query parameters to `GET /api/todos` for `completed` and `q`.

**Proposed Approach**

- Extend controller method signature to accept optional `@RequestParam(required=false)` for `completed` and `q`.
- Add a new service method that branches:
  - If both params null → call existing `getAllTodos()` to preserve default behavior.
  - If only `completed` provided → use repository query.
  - If only `q` provided → use repository query.
  - If both provided → use combined repository query.
- Add repository methods using Spring Data derived queries, e.g. `findByCompleted(Boolean completed)`, `findByTitleContainingIgnoreCase(String q)`, `findByCompletedAndTitleContainingIgnoreCase(Boolean completed, String q)`.

**Impacted Areas (file hints)**

- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

**Data model / API changes (conceptual only)**

- No schema changes.
- API: add optional query params to existing endpoint; response remains `List<Todo>`.

**UI/UX impacts**

- None in repo (no frontend present).

**Integration points / external dependencies**

- Spring Data JPA query derivation.

**Security / privacy / compliance**

- Validate `q` length defensively (avoid extremely large payloads); use JPA parameter binding (default) to avoid injection risk.

**Testing plan**

- Repository test (or `@DataJpaTest`) for title contains ignore case.
- Controller integration test (`@SpringBootTest` + MockMvc) verifying:
  - no params returns all
  - `completed=true` filters
  - `q=...` filters
  - combined filters

**Rollout strategy**

- Backwards compatible; no feature flag required. Ship with tests.

**Effort estimate**

- **3 SP**

**Definition of Done**

- [ ] Existing `GET /api/todos` without params unchanged
- [ ] Query params documented in plan/test names
- [ ] Integration tests passing

---

### KAN-76 (Due dates + overdue/due-soon endpoints) — Implementation Plan

**Objective**

Add optional dueDate field and two new read endpoints for time-based prioritization.

**Proposed Approach**

- Add nullable `dueDate` field to `Todo`.
  - Decision: `LocalDateTime` (see Unknowns table).
- Add repository queries:
  - Overdue: `completed=false AND dueDate < now`
  - Due-soon: `completed=false AND dueDate between now and now+window`
  - Exclude null dueDate by adding `dueDateIsNotNull` condition.
- Add service methods:
  - `getOverdueTodos(Clock clock)` (or use `LocalDateTime.now()` directly if no Clock injection pattern exists)
  - `getDueSoonTodos(int hours, Clock clock)`
- Add controller endpoints:
  - `GET /api/todos/overdue`
  - `GET /api/todos/due-soon?hours=n` with a default (conservative: require explicit `hours` to avoid assumptions; alternatively default to 24—leave as open decision)

**Impacted Areas (file hints)**

- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`

**Data model / API changes (conceptual only)**

- Schema: add nullable column `due_date` (exact naming depends on JPA naming strategy).
- API:
  - Existing POST continues accepting Todo JSON; clients may optionally include `dueDate`.
  - New endpoints return `List<Todo>`.

**UI/UX impacts**

- None in repo.

**Integration points / external dependencies**

- Time source: Java time.

**Security / privacy / compliance**

- Validate `hours` is positive and within a safe bound (e.g., <= 24*365) to avoid expensive queries.

**Testing plan**

- Repository tests using fixed timestamps.
- Service tests validating exclusion of null dueDate.
- Controller integration tests for endpoints.

**Rollout strategy**

- Backwards compatible additive field and endpoints.
- If persistent DB exists later, ensure nullable column addition is safe (no NOT NULL).

**Effort estimate**

- **5 SP**

**Definition of Done**

- [ ] `dueDate` persisted and nullable
- [ ] `/overdue` and `/due-soon` endpoints implemented
- [ ] Todos without dueDate excluded
- [ ] Tests cover overdue/due-soon selection

---

### KAN-78 (PATCH title update) — Implementation Plan

**Objective**

Allow partial updates to a todo without impacting completion endpoint.

**Proposed Approach**

- Introduce a small request DTO (conceptually) for PATCH containing nullable fields (`title`, optionally `dueDate`). Avoid using the entity directly for PATCH to prevent accidental updates.
- Service method:
  - Load todo by id (not found → NOT_FOUND)
  - If `title != null` then update
  - If `dueDate != null` update only if story 76 implemented
  - Persist and return updated entity
- Controller: `@PatchMapping("/{id}")` returns updated todo (or `ResponseEntity<Todo>`).

**Impacted Areas (file hints)**

- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- (New DTO class would be added under a new package, e.g., `.../dto`, but this plan does not implement code.)

**Data model / API changes (conceptual only)**

- New endpoint: `PATCH /api/todos/{id}`
- Request body: JSON with optional `title` (and optional `dueDate`).

**UI/UX impacts**

- None in repo.

**Integration points / external dependencies**

- None beyond Spring MVC.

**Security / privacy / compliance**

- Validate title not blank (if current system allows blank titles, treat as open decision; prefer minimal validation to not break existing create behavior).

**Testing plan**

- Controller integration tests:
  - PATCH title only updates title
  - PATCH unknown id returns 404
  - PATCH empty body is no-op (open decision; treat as 200 with unchanged entity or 400; decide conservatively as 200 no-op)

**Rollout strategy**

- Additive endpoint; no flag required.

**Effort estimate**

- **3 SP**

**Definition of Done**

- [ ] PATCH endpoint exists and updates only provided fields
- [ ] Does not modify completion semantics
- [ ] 404 behavior tested

---

### KAN-79 (Bulk complete / bulk delete) — Implementation Plan

**Objective**

Enable efficient batch operations with summary response.

**Proposed Approach**

- Add request DTO: `ids: List<Long>`.
- Service logic:
  - If ids empty/null → return summary with requestedCount=0.
  - Fetch all existing todos by ids (`findAllById`).
  - Determine `notFoundIds` by set difference.
  - For bulk complete:
    - Set `completed=true` on fetched todos; saveAll.
  - For bulk delete:
    - deleteAllById for found ids (or deleteAll in batch).
  - Return a response DTO with counts and notFoundIds.
- Controller endpoints:
  - `POST /api/todos/bulk-complete`
  - `POST /api/todos/bulk-delete`
  - Return `200 OK` with summary JSON.

**Impacted Areas (file hints)**

- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (may not need changes because JpaRepository already supports `findAllById` and `deleteAllById`)

**Data model / API changes (conceptual only)**

- No schema changes.
- New endpoints with request/response DTOs.

**UI/UX impacts**

- None in repo.

**Integration points / external dependencies**

- None beyond Spring Data.

**Security / privacy / compliance**

- Validate ids list size (avoid huge batch requests). Consider max of e.g. 1000 (open decision).

**Testing plan**

- Integration tests:
  - bulk-complete updates existing and returns notFoundIds
  - bulk-delete deletes existing and returns notFoundIds
  - empty ids returns requestedCount 0

**Rollout strategy**

- Additive endpoints.

**Effort estimate**

- **5 SP**

**Definition of Done**

- [ ] Bulk endpoints implemented
- [ ] Summary response includes requestedCount + updated/deletedCount + notFoundIds
- [ ] Handles empty list
- [ ] Tests pass

---

### KAN-80 (createdAt/completedAt timestamps) — Implementation Plan

**Objective**

Record basic audit timestamps for creation and completion.

**Proposed Approach**

- Add nullable `createdAt` and `completedAt` fields to `Todo`.
- For `createdAt`, use JPA lifecycle callback (e.g., `@PrePersist`) to set if null.
- For `completedAt`, update in existing completion flow (`TodoService#updateTodo`):
  - When setting `completed=true`, if `completedAt` is null set to now.
  - If already completed, do not change `completedAt`.
- Keep controller endpoint behavior the same (still `void` return) to avoid breaking clients; timestamps will be visible in GET responses.

**Impacted Areas (file hints)**

- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`

**Data model / API changes (conceptual only)**

- Schema: add nullable columns for timestamps.
- API: additive fields on existing JSON entity.

**UI/UX impacts**

- None in repo.

**Integration points / external dependencies**

- Time source: Java time.

**Security / privacy / compliance**

- No PII added. Ensure timestamps are server-controlled (not client-supplied) for createdAt/completedAt to preserve audit value.

**Testing plan**

- Service test:
  - createTodo sets createdAt
  - updateTodo sets completedAt once
- Integration test verifying GET includes timestamps after operations.

**Rollout strategy**

- Additive nullable fields; safe for existing data.

**Effort estimate**

- **3 SP**

**Definition of Done**

- [ ] createdAt auto set on persist
- [ ] completedAt set when completed via existing endpoint
- [ ] No change to existing endpoint semantics
- [ ] Tests added

## 6. Milestones & Sequencing

1. **Milestone A (Filtering foundation):** KAN-77
   - Rationale: no schema change; improves usability immediately; sets pattern for query params and repository queries.
2. **Milestone B (Time-based prioritization):** KAN-76
   - Rationale: introduces dueDate and new read endpoints; depends on query patterns established.
3. **Milestone C (Edit capability):** KAN-78
   - Rationale: PATCH can optionally include dueDate once available.
4. **Milestone D (Batch ops):** KAN-79
   - Rationale: introduces request/response DTO patterns and more complex service logic.
5. **Milestone E (Audit timestamps):** KAN-80
   - Rationale: touches entity lifecycle and completion flow; lower priority and can be last.

## 7. Risks & Mitigations

- **Risk:** Inconsistent error handling (RuntimeException → 500) for not-found IDs.
  - **Mitigation:** For new endpoints, standardize to NOT_FOUND using Spring mechanisms; optionally add `@ControllerAdvice` later (out of scope for this plan file change).
- **Risk:** Date/time serialization/zone confusion for dueDate and timestamps.
  - **Mitigation:** Use ISO-8601 defaults; document expectation; add tests asserting parseable format.
- **Risk:** Query performance if ids list or dueSoon window is unbounded.
  - **Mitigation:** Validate input bounds and enforce reasonable max sizes.
- **Risk:** Introducing new fields changes JSON returned from existing endpoints.
  - **Mitigation:** Additive fields only; clients ignoring unknown JSON fields should remain compatible; avoid removing/renaming existing fields.

## 8. QA / Validation Strategy

- **Local dev smoke:**
  - `./mvnw test`
  - `./mvnw spring-boot:run`
  - Exercise endpoints via curl/Postman.
- **Test data:**
  - Seed a few todos with completed true/false, with/without dueDate, dueDate past/near/future.
- **Validation checks:**
  - Ensure `GET /api/todos` without params returns all
  - Ensure overdue/due-soon exclude null dueDate
  - Ensure bulk operations return accurate counts and notFoundIds

## 9. Release / Deployment Notes

- No CI/CD evidence in repo; ensure Maven build remains green.
- If Docker image is used, no change needed (code-level only).
- Consider adding minimal logging around bulk operations and time-based filters for troubleshooting (conceptual; not implemented here).

## 10. Open Decisions

- Decide final `dueDate` type (`LocalDate` vs `LocalDateTime`) and `due-soon` parameter name (`hours` vs `days`) and whether there is a default window.
- Decide standard error response format across endpoints (keep legacy 500s vs standardize to 404/400 for new work).
- Decide maximum allowed bulk ids length and maximum due-soon window to prevent abuse.
