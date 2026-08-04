# Implementation Plan for KAN-66..KAN-70

Date: 2026-08-04

## 1. Executive Summary
- Deliver additive Todo enhancements (due dates, priority, tags, bulk ops) while keeping existing CRUD endpoints backwards-compatible.
- Introduce a dedicated search endpoint (`GET /api/todos/search`) to centralize filtering/sorting logic.
- Add an explicit update endpoint (`PUT /api/todos/{id}`) for editable fields, leaving the existing completion endpoint unchanged.
- Support tagging as an optional Todo field and provide a distinct-tag aggregation endpoint (`GET /api/todos/tags`).
- Improve efficiency with a bulk operations endpoint (`POST /api/todos/bulk`) supporting complete/uncomplete/delete.
- Add operational readiness via Spring Boot Actuator health/info endpoints.
- Add OpenAPI documentation (Swagger UI + `/v3/api-docs`) to document all endpoints.
- Use conservative, reversible design choices for unknowns (e.g., feature flags, minimal schema changes, tolerant parsing).
- Ensure coverage via unit + slice/integration tests around repository queries and controller contracts.
- Sequence work to land schema/domain changes first, then endpoints, then docs/ops.

## 2. Current State Summary

### Repo structure (as evidenced)
- Root: `pom.xml`, `Dockerfile`, Maven wrapper (`mvnw`, `mvnw.cmd`)
- Backend code: `src/main/java/...`
- Config: `src/main/resources/application.properties`
- Tests: `src/test/java/...`

### Runtime/stack, frameworks, tooling
- Java 17 (`pom.xml` `<java.version>17</java.version>`)
- Spring Boot 3.4.1 (`pom.xml` parent `spring-boot-starter-parent`)
- Spring Web + Spring Data JPA + H2 (`pom.xml` dependencies)
- Tests: `spring-boot-starter-test` (JUnit 5)
- DB: in-memory H2 configured in `src/main/resources/application.properties`
- Docker: `Dockerfile` present (deployment/containerization approach implied)

### Key domains/modules
- Todo domain entity: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- REST controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- Service layer: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- Persistence: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (extends `JpaRepository`)

### Existing APIs / data flows
- Base path: `/api/todos` (`TodoController`)
  - `GET /api/todos` → `TodoService.getAllTodos()` → `TodoRepository.findAll()`
  - `POST /api/todos` → `TodoService.saveTodo(todo)` → `TodoRepository.save(todo)`
  - `DELETE /api/todos/{id}` → `TodoService.deleteTodo(id)` → `TodoRepository.deleteById(id)`
  - `PUT /api/todos/{id}/completed` → `TodoService.updateTodo(id)` sets `completed=true` and saves
- Error handling: `TodoService.updateTodo()` throws `RuntimeException` when not found; controller currently returns `void` for completion and delete.

### Deployment approach (if present)
- `Dockerfile` exists; specifics not analyzed beyond presence (unknown runtime entrypoint/ports without inspecting file contents).

## 3. Jira Story Breakdown

> Source: user-provided story text in this chat (KAN-66..KAN-70)

### KAN-66 — Add Todo due dates & priority with advanced filtering/sorting endpoint
- **Description:** Add optional `dueDate` and `priority` (LOW/MEDIUM/HIGH). Add `GET /api/todos/search` with optional filters: `completed`, `priority`, `dueBefore`, `dueAfter`, `titleContains`, plus `sortBy` and `sortDir`.
- **Acceptance criteria:** persistence via JPA/H2; search endpoint filtering + sorting; `/search` with no params matches `GET /api/todos`; existing endpoints unchanged; tests for filtering/sorting and regression of `GET /api/todos` schema.
- **Mapping to repo:**
  - Entity changes: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
  - Controller endpoint: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service query orchestration: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Repository filtering: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

### KAN-67 — Add “update todo details” endpoint
- **Description:** Add `PUT /api/todos/{id}` to update editable fields (`title` minimum; also `dueDate`, `priority` when present). Must not affect `PUT /api/todos/{id}/completed`.
- **Acceptance criteria:** returns updated Todo; 404 when not found; partial updates supported; completion endpoint unchanged; tests.
- **Mapping to repo:**
  - Controller: `TodoController.java`
  - Service: `TodoService.java`
  - Repository: `TodoRepository.java`

### KAN-68 — Add Todo tags + endpoint to list distinct tags
- **Description:** Add optional tags on Todo and `GET /api/todos/tags` returning distinct tags and counts. Optionally add tag filtering via `/search`.
- **Acceptance criteria:** tags persisted via JPA (`@ElementCollection` suggested); tags endpoint; optional search filter; existing endpoints unchanged.
- **Mapping to repo:**
  - Entity: `Todo.java`
  - Controller/service: `TodoController.java`, `TodoService.java`
  - Repository: `TodoRepository.java` (for aggregation query)

### KAN-69 — Add bulk operations endpoint
- **Description:** Add `POST /api/todos/bulk` with `operation` COMPLETE/UNCOMPLETE/DELETE and `ids[]`. Response: summary counts + `notFoundIds`.
- **Acceptance criteria:** supports all ops; idempotent COMPLETE; single-item endpoints unchanged; tests.
- **Mapping to repo:**
  - Controller/service/repo: `TodoController.java`, `TodoService.java`, `TodoRepository.java`

### KAN-70 — Add health/info endpoints and basic OpenAPI docs
- **Description:** Add Spring Boot Actuator health/info and OpenAPI/Swagger UI.
- **Acceptance criteria:** `/actuator/health` UP; OpenAPI includes Todo endpoints; Swagger UI accessible at least in dev/default; regressions avoided.
- **Mapping to repo:**
  - Build deps: `pom.xml`
  - Config: `src/main/resources/application.properties`

## 4. Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Exact response schema expectations for `GET /api/todos` once new fields exist (should it include new fields or exclude?) | `TodoController.java` returns `List<Todo>` directly; no DTO layer present | Could break clients expecting only 3 fields; or could fail AC if fields must be omitted | Keep entity fields but consider introducing response DTOs only if required; otherwise accept that Jackson will serialize new nullable fields (non-breaking for most clients). If strict schema needed, add DTO later behind a flag. | Stakeholder review + contract test against existing clients; verify AC wording "at minimum" and "unchanged" interpretation |
| Date format/timezone for `dueDate` and query params (`dueBefore`, `dueAfter`) | No date handling code in repo | Parsing issues; inconsistent filtering | Use `LocalDate` for due date (date-only) and accept ISO-8601 (`YYYY-MM-DD`) query params; document in OpenAPI. | Confirm with product; add controller tests asserting accepted format |
| Priority representation | No existing enum/types | Wrong ordering/filter semantics | Use enum `LOW/MEDIUM/HIGH` exactly as story suggests; default null. | Confirm with API consumer; add tests for parsing and filtering |
| Search implementation style (derived query methods vs Specifications/Criteria) | `TodoRepository` extends `JpaRepository` only | Complexity/time risk | Use Spring Data JPA `Specification`/Criteria in service (or add `JpaSpecificationExecutor` to repository) for combinatorial filters; keep endpoint additive. | Review with team; ensure query plans acceptable for H2/in-memory |
| Partial update semantics for `PUT /api/todos/{id}` (null vs omitted) | No DTOs; currently binds request directly to entity in `POST` | Risk overwriting fields unintentionally | Introduce an update request DTO (conceptual) where fields are nullable and only applied if non-null; leave entity unchanged when absent. | Add controller/service tests for partial update |
| Tag persistence and aggregation approach | No tag feature currently | Incorrect query/perf | Use `@ElementCollection` of `Set<String>` on Todo; for counts, use JPQL/group-by or repository method returning projection. | Validate with H2; add integration test verifying counts |
| Bulk endpoint error handling (HTTP codes for partial not found) | No standardized error model | Client confusion | Return 200 with summary including `notFoundIds`; only 400 for invalid payload (e.g., empty ids, unknown operation). | Stakeholder review; document in OpenAPI |
| Actuator exposure/security posture | No Spring Security dependency in `pom.xml`; no auth configured | Exposing too much info in prod | Expose only `health` and `info` by default; keep details minimal. Gate Swagger UI/Actuator exposure via properties/profile if needed. | Security review; verify environment configs |
| Swagger/OpenAPI library choice for Spring Boot 3 | `pom.xml` lacks OpenAPI deps | Dependency mismatch risk | Use `springdoc-openapi-starter-webmvc-ui` compatible with Spring Boot 3 (exact version TBD). | Validate dependency compatibility in CI build |

## 5. Implementation Plan (Story-by-Story)

### Estimation method
- **Story points (SP)** using Fibonacci-ish scale: 1, 2, 3, 5, 8
  - 1 = very small change, low risk
  - 3 = medium, multiple files + tests
  - 5 = larger, new endpoints + query logic + tests

---

### KAN-66 (Search + dueDate + priority)

**Objective**
- Add optional `dueDate` and `priority` fields to Todos and introduce an additive search endpoint with filtering and sorting.

**Proposed approach**
- Extend `Todo` entity with nullable `dueDate` and `priority`.
- Add a new controller method `GET /api/todos/search` that accepts optional query params.
- Implement filtering/sorting in service using Spring Data constructs:
  - Option A: Add `JpaSpecificationExecutor<Todo>` to `TodoRepository` and build `Specification<Todo>` dynamically.
  - Option B: Use `CriteriaBuilder` with `EntityManager` (more boilerplate).
- Conservative decision: prefer Option A (minimal code and aligns with Spring Data patterns) while keeping `GET /api/todos` unchanged.
- Sorting: map `sortBy` to a whitelist of allowed fields (e.g., `id`, `title`, `completed`, `dueDate`, `priority`) to avoid arbitrary property access.

**Impacted areas (file path hints)**
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- Tests under `src/test/java/...`

**Data model / API changes (conceptual only)**
- DB: add nullable columns `due_date` and `priority` (Hibernate auto-ddl in H2 unless configured otherwise; migration tooling not present).
- API:
  - New endpoint: `GET /api/todos/search`
  - Query params: 
    - `completed` (boolean)
    - `priority` (enum string)
    - `dueBefore` / `dueAfter` (ISO date)
    - `titleContains` (string)
    - `sortBy`, `sortDir`

**UI/UX impacts**
- None in repo (no frontend present).

**Integration points / external dependencies**
- None beyond Spring Data JPA and H2 already present.

**Security / privacy / compliance**
- Inputs should be validated (e.g., invalid enum → 400).
- Avoid SQL injection by using Specifications/typed criteria.

**Testing plan**
- Repository/service integration tests with H2:
  - Create multiple Todos with varying due dates/priorities/completed.
  - Assert filtering by `completed=true` returns only completed.
  - Assert filtering by `dueBefore` works.
  - Assert sorting by `dueDate` asc/desc.
  - Assert `/search` with no params returns same set as `/api/todos`.
- Controller tests (MockMvc): query param parsing, 400 on invalid `priority` or `sortBy`.

**Rollout strategy**
- Additive endpoint only.
- Consider feature flag via property (e.g., `todo.search.enabled=true`) if needed; default enabled in dev.

**Effort estimate**: **5 SP**

**Definition of Done**
- [ ] Entity updated with nullable fields
- [ ] `/api/todos/search` implemented with required filters/sort
- [ ] Backwards compatibility verified for existing endpoints
- [ ] Automated tests for filtering/sorting/default behavior
- [ ] Basic documentation in OpenAPI once KAN-70 lands

---

### KAN-67 (Update todo details)

**Objective**
- Provide `PUT /api/todos/{id}` for updating editable fields without impacting completion endpoint.

**Proposed approach**
- Add a dedicated update request model (DTO) conceptually to avoid overwriting fields.
- In service: fetch by id; apply only provided (non-null) fields; save.
- If not found: return 404 (requires controller-level exception mapping or returning `ResponseEntity`).

**Impacted areas**
- `TodoController.java` (new PUT mapping)
- `TodoService.java` (new update method)
- Possibly an exception handler class (not currently present) — if added later, keep minimal.

**Data model / API changes (conceptual only)**
- API:
  - `PUT /api/todos/{id}` with body supporting `title`, optionally `dueDate`, `priority`, `tags` if KAN-68 present.
  - Response: updated Todo representation.

**UI/UX impacts**
- None.

**Integration points**
- None.

**Security considerations**
- Validate `title` (non-empty) if required; requirement not specified → keep permissive but avoid nulling unintentionally.

**Testing plan**
- Controller/service tests:
  - Update title success.
  - Update non-existent id returns 404.
  - Partial update does not overwrite existing dueDate/priority when omitted.
  - Regression: `PUT /api/todos/{id}/completed` still sets completed true.

**Rollout strategy**
- Additive endpoint; no migration concerns beyond entity changes already introduced.

**Effort estimate**: **3 SP**

**Definition of Done**
- [ ] `PUT /api/todos/{id}` implemented
- [ ] 404 behavior implemented and tested
- [ ] Partial update semantics tested
- [ ] Completion endpoint regression test added

---

### KAN-68 (Tags + distinct tag listing)

**Objective**
- Add optional tags for Todos and provide a distinct tag + count endpoint.

**Proposed approach**
- Add `tags` as `Set<String>` on `Todo` with `@ElementCollection`.
- Extend create/update to accept tags (since controller currently binds directly to `Todo`, it will accept new JSON field automatically; if DTOs are introduced for KAN-67, include tags there).
- Implement `GET /api/todos/tags`:
  - Repository query returning tag counts (projection interface or DTO).
  - If implementing tag filter in KAN-66 search, add optional `tag` query param and predicate `tags contains`.

**Impacted areas**
- `Todo.java` (new element collection)
- `TodoController.java` (new GET mapping)
- `TodoService.java` (aggregation method)
- `TodoRepository.java` (custom query for tag counts)

**Data model / API changes (conceptual only)**
- DB: new collection table for tags (Hibernate-managed) e.g., `todo_tags` with `todo_id`, `tag`.
- API:
  - `GET /api/todos/tags` → `[ { "tag": "work", "count": 3 } ]`
  - Optional: `GET /api/todos/search?tag=work`

**UI/UX impacts**
- None.

**Integration points**
- None.

**Security considerations**
- Validate tags: trim, enforce max length? Not specified → keep minimal; avoid nulls.

**Testing plan**
- Integration test:
  - Create todos with overlapping tags.
  - Assert `/tags` returns distinct tags with accurate counts.
  - If tag filter in `/search`: assert only matching todos returned.

**Rollout strategy**
- Additive.

**Effort estimate**: **5 SP**

**Definition of Done**
- [ ] Tags persisted and round-trip via API
- [ ] `/api/todos/tags` returns distinct tags + counts
- [ ] Tests for counts and regression (creating without tags)

---

### KAN-69 (Bulk operations)

**Objective**
- Provide a bulk endpoint for complete/uncomplete/delete by IDs with a summary response.

**Proposed approach**
- Add request model conceptually:
  - `{ "operation": "COMPLETE", "ids": [1,2,3] }`
- Service:
  - Fetch existing todos by ids (e.g., `findAllById`).
  - Determine `notFoundIds` by set difference.
  - Apply operation:
    - COMPLETE: set completed true
    - UNCOMPLETE: set completed false
    - DELETE: delete by ids
- Ensure idempotency for COMPLETE (already true → no error).

**Impacted areas**
- `TodoController.java` (new POST mapping)
- `TodoService.java` (bulk handler)
- `TodoRepository.java` (may use existing `findAllById`, `deleteAllByIdInBatch`)

**Data model / API changes (conceptual only)**
- New endpoint: `POST /api/todos/bulk`
- Response model conceptually:
  - `{ "requested": 3, "processed": 2, "notFoundIds": [999] }`

**UI/UX impacts**
- None.

**Integration points**
- None.

**Security considerations**
- Validate payload: operation required; ids non-empty.

**Testing plan**
- Integration tests:
  - Mixed ids (existing + missing) returns correct `notFoundIds`.
  - Each operation works.
  - Existing single-item endpoints still function.

**Rollout strategy**
- Additive.

**Effort estimate**: **3 SP**

**Definition of Done**
- [ ] `/api/todos/bulk` implemented
- [ ] Summary response includes `notFoundIds`
- [ ] Tests for all operations + mixed ids

---

### KAN-70 (Actuator + OpenAPI)

**Objective**
- Add health/info endpoints for operations and OpenAPI docs for discoverability.

**Proposed approach**
- Add dependency: `spring-boot-starter-actuator`.
- Configure exposure in `application.properties`:
  - expose only `health,info`
  - configure health details minimal.
- Add OpenAPI dependency:
  - `org.springdoc:springdoc-openapi-starter-webmvc-ui` (version to be chosen based on Spring Boot 3.4.1 compatibility).

**Impacted areas**
- `pom.xml` (add dependencies)
- `src/main/resources/application.properties` (exposure settings)

**Data model / API changes (conceptual only)**
- New endpoints:
  - `/actuator/health`, `/actuator/info`
  - `/v3/api-docs`, `/swagger-ui.html` (or `/swagger-ui/index.html` depending on springdoc version)

**UI/UX impacts**
- Swagger UI page for developers.

**Integration points**
- None.

**Security considerations**
- Do not expose sensitive actuator endpoints.
- Consider disabling Swagger UI in production via profile/property if required.

**Testing plan**
- Smoke test:
  - app starts; `/actuator/health` returns UP.
  - `/v3/api-docs` returns JSON containing `/api/todos` paths.

**Rollout strategy**
- Additive; gate Swagger UI with config if needed.

**Effort estimate**: **2 SP**

**Definition of Done**
- [ ] Actuator endpoints reachable
- [ ] OpenAPI docs generated and include Todo endpoints
- [ ] Configuration limits actuator exposure

## 6. Milestones & Sequencing

1. **Milestone A — Domain foundations (KAN-66 base entity fields)**
   - Add `dueDate`, `priority` (and optionally prepare for tags) first to unblock all other endpoints.
2. **Milestone B — Query + update capabilities (KAN-66 search, KAN-67 update)**
   - Search endpoint enables filtering/sorting; update endpoint enables editing.
3. **Milestone C — Organization + scale (KAN-68 tags, KAN-69 bulk)**
   - Tags endpoint + optional tag filter; bulk operations for efficiency.
4. **Milestone D — Ops + docs (KAN-70)**
   - Actuator + OpenAPI once endpoints stabilized.

Dependencies:
- KAN-67 depends conceptually on KAN-66 for `dueDate/priority` update support.
- KAN-68 tag filtering depends on KAN-66 search if implemented there.

## 7. Risks & Mitigations
- **Backwards compatibility risk** (new fields serialized in existing endpoints): mitigate with optional fields, consider DTO layer only if required.
- **Query complexity risk** for combinatorial filters: mitigate by using Specifications and whitelisting sort fields.
- **Inconsistent date parsing**: mitigate by choosing ISO LocalDate and adding controller tests.
- **Actuator exposure risk**: mitigate by limiting exposed endpoints and details.
- **Lack of standardized error handling**: mitigate by introducing minimal exception mapping to return 404/400 consistently.

## 8. QA / Validation Strategy
- Test env: local + CI using H2 in-memory (`application.properties`).
- Test data: seed Todos with permutations (completed, priorities, due dates, tags).
- Smoke checks:
  - `GET /api/todos` works as before
  - `POST /api/todos` with only `{ "title": "x" }` works
  - `PUT /api/todos/{id}/completed` still works
  - New endpoints return expected shapes

## 9. Release / Deployment Notes
- Maven build remains standard (`./mvnw test`, `./mvnw spring-boot:run`).
- Docker image build may need to include any new deps automatically via Maven build.
- Observability: Actuator health enables basic uptime monitoring.

## 10. Open Decisions
- Whether to keep `GET /api/todos` response strictly limited to `id/title/completed` vs allowing new nullable fields.
- Whether `dueDate` is date-only (`LocalDate`) or timestamp (`Instant/OffsetDateTime`).
- Whether to include tag filtering as part of KAN-66 search (recommended) or keep it separate.
- Exact Swagger/OpenAPI exposure rules per environment (dev-only vs all).
