# Implementation Plan for Jira Stories (KAN-51 .. KAN-55)

**Date:** 2026-07-29

## 1) Executive Summary

- Repository is a minimal Spring Boot 3.4.x REST API with H2 in-memory DB and Spring Data JPA; it currently supports basic Todo CRUD-ish operations (list/create/delete/mark-completed).
- Jira scope adds five additive API enhancements: advanced listing (filter/search/sort/paginate), due dates + overdue endpoint, bulk operations, partial update via PATCH + description field, and OpenAPI/Swagger documentation.
- Plan is intentionally backwards compatible: existing endpoint paths and default behaviors remain unchanged when new optional parameters/fields are absent.
- Prefer Spring Data idioms already in use (JpaRepository, Pageable/Sort) and avoid large refactors; introduce new DTOs only where required (e.g., paginated wrapper or bulk request/response bodies).
- Error handling is currently minimal (RuntimeException); plan proposes adding consistent 400/404 responses via controller advice (conceptual in this plan).
- Database migrations tooling is not present; schema evolution is expected via Hibernate auto-DDL against H2. Plan keeps fields nullable and adds validation steps to confirm runtime DDL behavior.
- Testing currently only verifies Spring context starts; plan adds focused unit/integration tests for new behaviors using Spring Boot test stack.
- Dockerfile exists to build/run the service; plan calls out verifying new endpoints in container runtime and ensuring docs endpoints are accessible.
- Rollout should be incremental: implement Story 1 + baseline error handling first (enables Story 5 docs to be accurate), then data model additions (Stories 2/4), then bulk ops (Story 3), finally Swagger (Story 5).

## 2) Current State Summary

### Repo structure (as of `main`)

- `pom.xml` — Maven build; Spring Boot dependencies.  
- `Dockerfile` — multi-stage build with Maven + OpenJDK 17 runtime.  
- `src/main/java/com/sriram/my/ToDoApplication.java` — Spring Boot entrypoint.
- `src/main/java/com/sriram/my/todo/app/`
  - `controller/TodoController.java`
  - `service/TodoService.java`
  - `repository/TodoRepository.java`
  - `model/Todo.java`
- `src/main/resources/application.properties` — H2 in-memory datasource; H2 console enabled.
- `src/test/java/com/example/demo/ToDoApplicationTests.java` — context load test.

### Runtime/stack, frameworks, tooling (evidence)

- Java 17 (`pom.xml` property `java.version=17`).
- Spring Boot `3.4.1` parent (`pom.xml`).
- REST: `spring-boot-starter-web`.
- Persistence: `spring-boot-starter-data-jpa` with `h2` runtime.
- Tests: `spring-boot-starter-test`.
- No explicit Flyway/Liquibase; schema changes rely on Hibernate DDL (not explicitly configured; default Boot behavior applies).

### Key domains/modules

- **Todo domain**: `Todo` entity (`src/main/java/com/sriram/my/todo/app/model/Todo.java`) with fields:
  - `id: Long` (IDENTITY)
  - `title: String`
  - `completed: Boolean` (default false)
- **Controller**: `TodoController` exposes:
  - `GET /api/todos` → list all Todos
  - `POST /api/todos` → create
  - `DELETE /api/todos/{id}` → delete
  - `PUT /api/todos/{id}/completed` → mark completed
- **Service**: `TodoService` delegates to repository; update sets `completed=true` and saves.
- **Repository**: `TodoRepository extends JpaRepository<Todo, Long>`.

### Existing APIs/data flows

- Controller → Service → Repository → H2.
- Response types are currently simple (e.g., `List<Todo>` for listing). No DTO layer.
- Error behavior:
  - `TodoService.updateTodo` throws `RuntimeException("Todo not found...")` if missing; no explicit `@ExceptionHandler` mapping.
  - Delete uses `deleteById` (Spring may throw `EmptyResultDataAccessException` if ID missing; current controller returns void).

### Deployment approach

- Dockerfile builds via `mvn clean package` then runs the generated JAR on port `8080`.
- No CI/CD config found in repo root.

## 3) Jira Story Breakdown

> Source: Jira stories provided in prompt (KAN-51 .. KAN-55). This plan maps story intent to repo modules/paths.

### KAN-51 — Add advanced Todo listing filters + sorting + pagination (completed/title search)

- **Description**: Enhance `GET /api/todos` with optional query parameters for `completed`, `query` (title contains, case-insensitive), `sort`, `page`, `size`. Preserve existing behavior when no query params are provided.
- **Acceptance Criteria (from story)**:
  - No params → same results and JSON shape as today.
  - `completed=true|false` filter.
  - `query=<text>` case-insensitive contains on title.
  - `page`/`size` paginated result (either `Page<Todo>` or wrapper DTO).
  - `sort=title,asc|desc` sorting.
  - Invalid params → `400` with clear error.
  - Other endpoints unaffected.
- **Repo mapping**:
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java` (`@GetMapping`).
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java` (`getAllTodos`).
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (add derived queries and/or `JpaSpecificationExecutor`).

### KAN-52 — Add Todo due date + overdue filtering endpoint

- **Description**: Add nullable `dueDate` (e.g., `LocalDate`) to Todo; new endpoint `GET /api/todos/overdue` returning `completed=false` and `dueDate < today`.
- **Acceptance Criteria (from story)**:
  - `dueDate` persisted; backward compatible POST.
  - New overdue endpoint returns overdue todos or empty list.
  - `GET /api/todos` unchanged when no new params.
  - Automated test for overdue logic and backward compatibility.
- **Repo mapping**:
  - Entity: `src/main/java/com/sriram/my/todo/app/model/Todo.java`.
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`.
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (new query method).

### KAN-53 — Add bulk complete + bulk delete operations

- **Description**: Add endpoints to complete/delete multiple todos by IDs with partial success summary.
- **Acceptance Criteria (from story)**:
  - New `PUT /api/todos/...bulk...` completes all found IDs.
  - New `DELETE /api/todos...bulk...` deletes all found IDs.
  - Summary response includes counts and `notFoundIds`; should not fail whole request due to missing IDs.
  - Existing single-item endpoints unchanged.
  - Automated tests.
- **Repo mapping**:
  - Controller: `TodoController`.
  - Service: `TodoService`.
  - Repository: `TodoRepository`.

### KAN-54 — Add notes/description field + PATCH partial update

- **Description**: Add nullable `description`; add `PATCH /api/todos/{id}` to update subset of fields (at least `title`, `description`; optionally `completed`).
- **Acceptance Criteria (from story)**:
  - `description` persisted.
  - PATCH updates only provided fields.
  - 404 if todo not found.
  - Existing endpoints unchanged.
  - Automated test.
- **Repo mapping**:
  - Entity: `Todo`.
  - Controller: `TodoController` (new mapping).
  - Service: `TodoService` (new update method).

### KAN-55 — Add API documentation via OpenAPI/Swagger UI

- **Description**: Add springdoc OpenAPI and expose Swagger UI + `/v3/api-docs`.
- **Acceptance Criteria (from story)**:
  - Swagger UI endpoint accessible.
  - OpenAPI spec includes all endpoints.
  - Functional behavior unchanged.
  - Docs include schemas and query params for listing.
- **Repo mapping**:
  - Build config: `pom.xml` (add `org.springdoc:springdoc-openapi-starter-webmvc-ui`).
  - Optional annotations: `TodoController`.
  - Optional config: `src/main/resources/application.properties`.

## 4) Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Whether API clients rely on `GET /api/todos` returning a raw JSON array (vs allowing pagination wrapper) | `TodoController.java` returns `List<Todo>` | Breaking change if response becomes object wrapper by default | Keep default response as today when no pagination params; only return `Page`/wrapper when `page` or `size` is provided (content negotiation by params) | Add contract test + confirm with consumers; inspect API usage logs if available |
| Supported sort fields besides `title` (e.g., `id`, `completed`, `dueDate`) | `Todo.java` fields only show `id,title,completed` | If allow arbitrary sort, could expose errors/500s | Restrict to allowlist of known fields; reject others with 400 | Add unit tests for invalid sort; stakeholder sign-off on allowlist |
| How to implement filtering (derived query vs Specifications) | `TodoRepository` is only `JpaRepository` | Wrong approach may complicate future extension | Prefer minimal: use `JpaRepository` + derived methods; if too many combinations, extend with `JpaSpecificationExecutor` later | Spike/test with representative combinations; keep interfaces additive |
| Date semantics for overdue (`LocalDate` vs `LocalDateTime`, timezone) | No date fields in repo | Off-by-one-day errors across timezones | Choose `LocalDate` per story hint and compare with `LocalDate.now(ZoneId.systemDefault())`; keep dueDate nullable | Add tests around boundary dates; document timezone basis in Swagger |
| DB migration approach | No Flyway/Liquibase in `pom.xml` | Production DB may need migrations | Keep plan conceptual: rely on Hibernate auto-DDL for now; recommend adding migrations later (out of scope) | Verify runtime DDL output; confirm target deployment DB expectations |
| Error response format for 400/404 | No global exception handler present | Inconsistent client handling | Add a lightweight `@ControllerAdvice` plan to standardize error JSON (`message`, `details`) but keep minimal | Verify with integration tests; review with API consumers |
| Bulk endpoints exact paths and HTTP semantics | Story provides options | Inconsistent endpoint naming might cause rework | Use reversible path choice: `/api/todos/bulk` for delete and `/api/todos/bulk/completed` for complete (more conventional); document in Swagger | Stakeholder review; ensure no routing conflicts |
| PATCH supported fields beyond title/description | Story says optionally completed | Clients may expect completed updates | Support `completed` as optional in PATCH only if safe; keep existing completion endpoint | Add tests verifying PATCH does not overwrite unspecified fields |

## 5) Implementation Plan (Story-by-Story)

### Sizing method

- **Story Points (SP)** used for estimates:
  - **1 SP**: small change, localized, low risk
  - **3 SP**: moderate change across layers (controller/service/repo) + tests
  - **5 SP**: larger change incl. new API shapes/validation/error handling
  - **8 SP**: significant refactor or complex data/API changes (avoid if possible)

---

## KAN-51 — Advanced listing filters/sorting/pagination

### Objective
Add optional filtering (completed), search (title contains), sorting, and pagination to `GET /api/todos` while keeping the current behavior unchanged when no query parameters are supplied.

### Proposed Approach
- Extend `TodoController.getAllTodos()` to accept optional `@RequestParam`s:
  - `Boolean completed` (nullable)
  - `String query` (nullable)
  - `Integer page` and `Integer size` (nullable)
  - `String sort` (nullable; parse `field,direction`)
- Maintain backwards compatibility:
  - If **none** of these params are provided → call existing `todoService.getAllTodos()` and return `List<Todo>` as today.
  - If **any** are provided → route to a new service method that returns either:
    - `List<Todo>` when pagination not requested, or
    - a paginated response (decision recorded: return wrapper/`Page` only when `page/size` present).
- Repository strategy (minimal first):
  - Introduce derived queries such as:
    - `findByCompleted(Boolean completed)`
    - `findByTitleContainingIgnoreCase(String title)`
    - combinations as needed, or
  - If combinations explode, upgrade repository to `JpaSpecificationExecutor<Todo>` and build dynamic predicates.
- Validation:
  - Reject negative `page`/`size`.
  - Restrict sort field to allowlist (`id`, `title`, `completed` initially; `dueDate` after KAN-52).

### Impacted Areas (paths)
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- (new) likely DTO package under `src/main/java/com/sriram/my/todo/app/...` if pagination wrapper is introduced

### Data model / API changes (conceptual only)
- API: additive query params on `GET /api/todos`.
- Response:
  - Default: unchanged `[]` array of Todo.
  - When `page/size` provided: return a paginated structure. Options:
    - Spring `Page<Todo>` serialized (includes `content`, `totalElements`, etc.).
    - Custom DTO (e.g., `{ items, page, size, total }`).
  - Conservative choice: use Spring `Page<Todo>` to minimize custom code and align with Spring idioms.

### UI/UX impacts
- None (API-only; repo has no frontend).

### Integration points / external dependencies
- Spring Data `Pageable`, `Sort`.

### Security / privacy / compliance
- No auth present in repo; changes do not add new sensitive data.
- Ensure query parameters are validated to prevent unexpected exceptions (DoS via huge `size`). Consider max `size` cap (decision left open; see Unknowns).

### Testing plan
- Unit tests for service filtering logic (mock repository) OR slice tests with H2.
- Integration tests (`@SpringBootTest` + `TestRestTemplate` or `MockMvc`) verifying:
  - No params returns list (array) and includes all inserted records.
  - `completed` filter works.
  - `query` matches case-insensitively.
  - `sort` ordering.
  - Invalid params → 400.

### Rollout strategy
- Fully additive; deploy with no config changes.
- Optional: feature flag via property (e.g., `features.todos.listingV2=true`) if risk-averse; default enabled (reversible).

### Effort estimate
- **5 SP** (new controller param parsing + dynamic query + tests + error handling adjustments).

### Definition of Done checklist
- [ ] `GET /api/todos` unchanged with no params.
- [ ] Filtering/search/sort/pagination implemented per AC.
- [ ] 400 responses for invalid params.
- [ ] Tests added for all query behaviors.
- [ ] Swagger (KAN-55) updated accordingly later.

---

## KAN-52 — Due date + overdue endpoint

### Objective
Add optional due date to Todos and provide an endpoint to fetch overdue incomplete todos.

### Proposed Approach
- Update `Todo` entity to add `dueDate` as nullable.
  - Prefer `java.time.LocalDate` (per story).
- Ensure JSON serialization/deserialization works with Spring Boot defaults (Jackson JavaTime module is included by Boot starter web; verify).
- Add repository method to find overdue items:
  - Conceptually: `findByCompletedFalseAndDueDateBefore(LocalDate today)` while excluding null dueDate.
- Add controller endpoint `GET /api/todos/overdue` returning `List<Todo>`.

### Impacted Areas (paths)
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- Tests under `src/test/java/...`

### Data model / API changes (conceptual only)
- Add DB column `due_date` (Hibernate naming strategy dependent) for `dueDate`.
- POST payload becomes backward compatible: `{ "title": "..." }` still valid; `{ "title": "...", "dueDate": "2026-08-01" }` supported.
- New endpoint: `GET /api/todos/overdue`.

### UI/UX impacts
- None.

### Integration points / external dependencies
- Java time (`LocalDate`), Jackson date format (`YYYY-MM-DD`).

### Security / privacy / compliance
- No new PII.

### Testing plan
- Integration test:
  - Create todos with dueDate in past/future/null and completed true/false.
  - Verify overdue returns only incomplete with past dueDate.

### Rollout strategy
- Additive column; with H2 in-memory, schema recreated each run. For future persistent DB, would require migration (not in repo).

### Effort estimate
- **3 SP**.

### Definition of Done
- [ ] `dueDate` added and persisted.
- [ ] POST accepts with/without dueDate.
- [ ] `/api/todos/overdue` returns correct set.
- [ ] Tests for overdue behavior.

---

## KAN-53 — Bulk complete + bulk delete

### Objective
Support completing/deleting multiple todos in one request, returning a summary and tolerating missing IDs.

### Proposed Approach
- Define request body DTO: `{ "ids": [1,2,3] }`.
- Complete bulk:
  - Endpoint: `PUT /api/todos/bulk/completed`.
  - Service loads all found Todos via `findAllById(ids)` and sets `completed=true`, then `saveAll`.
- Delete bulk:
  - Endpoint: `DELETE /api/todos/bulk`.
  - Service determines found IDs; deletes found records; collects `notFoundIds` as set difference.
- Response DTO (summary):
  - `{ requestedCount, processedCount, notFoundIds }` with `processedCount` = updated/deleted.
- Do not error if some IDs not found; only error for invalid request (empty/null ids).

### Impacted Areas (paths)
- `TodoController.java`
- `TodoService.java`
- `TodoRepository.java` (may not need changes; `JpaRepository` already has `findAllById`, `deleteAllById`)
- New DTOs under a package like `.../dto` (conceptual; file placement to be decided during implementation)

### Data model / API changes (conceptual only)
- New endpoints only.

### UI/UX impacts
- None.

### Integration points / external dependencies
- None beyond Spring Data.

### Security / privacy / compliance
- Validate request size to avoid huge payloads (consider max IDs limit; unknown).

### Testing plan
- Integration tests:
  - Bulk complete where some IDs missing.
  - Bulk delete where some IDs missing.
  - Verify summary response fields.

### Rollout strategy
- Additive endpoints.

### Effort estimate
- **3 SP**.

### Definition of Done
- [ ] Bulk endpoints added with documented paths.
- [ ] Partial success summary implemented.
- [ ] Tests cover success and partial missing IDs.

---

## KAN-54 — Description field + PATCH partial update

### Objective
Add richer todo content and allow clients to update select fields without overwriting the entire entity.

### Proposed Approach
- Add nullable `description` field to `Todo`.
- Introduce PATCH endpoint `PATCH /api/todos/{id}`:
  - Request body DTO with nullable fields (e.g., `title`, `description`, optional `completed`).
  - Service loads todo by id; applies only non-null fields; saves.
- 404 handling:
  - Replace current `RuntimeException` with a domain exception or map it to 404 via controller advice (conceptual; aligns with KAN-51 invalid-param 400 requirement too).

### Impacted Areas (paths)
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `TodoController.java`
- `TodoService.java`
- Tests

### Data model / API changes (conceptual only)
- Add DB column for `description`.
- Add PATCH endpoint.

### UI/UX impacts
- None.

### Integration points / external dependencies
- None.

### Security / privacy / compliance
- Input validation: consider max length for description/title (no current constraints in entity). Keep minimal; validate non-empty title on create/update if required later.

### Testing plan
- Integration tests:
  - Create without description; patch description only; verify title unchanged.
  - Patch title only.
  - Patch non-existent id returns 404.

### Rollout strategy
- Additive field + endpoint.

### Effort estimate
- **5 SP** (field addition + new endpoint + error mapping + tests).

### Definition of Done
- [ ] `description` added; backward compatible create.
- [ ] PATCH updates only provided fields.
- [ ] Missing todo returns 404.
- [ ] Tests added.

---

## KAN-55 — OpenAPI/Swagger UI

### Objective
Provide interactive API docs for all Todo endpoints and their parameters.

### Proposed Approach
- Add dependency `org.springdoc:springdoc-openapi-starter-webmvc-ui` (version compatible with Spring Boot 3.4.x).
- Verify default endpoints:
  - `/v3/api-docs`
  - `/swagger-ui/index.html`
- Add OpenAPI annotations only if needed for clarity:
  - Document query params in `GET /api/todos` (completed/query/page/size/sort).
  - Document request/response DTOs for bulk and patch.
- Optional: set springdoc config in `application.properties` if paths need standardization.

### Impacted Areas (paths)
- `pom.xml`
- Potentially `TodoController.java`
- Potentially `src/main/resources/application.properties`

### Data model / API changes (conceptual only)
- Adds documentation endpoints only.

### UI/UX impacts
- Swagger UI provides web UI for developers.

### Integration points / external dependencies
- Springdoc OpenAPI.

### Security / privacy / compliance
- Swagger UI exposure in production may be undesirable; consider enabling only in dev profile (unknown). Conservative choice: enable by default for now (as story says “dev runtime”), and plan to gate by profile/property later.

### Testing plan
- Smoke test:
  - GET `/v3/api-docs` returns 200.
  - GET `/swagger-ui/index.html` returns 200.

### Rollout strategy
- Additive. If production concerns, introduce property-based enablement (open decision).

### Effort estimate
- **1–3 SP** (depending on annotation/documentation richness). Use **3 SP** if documenting examples and params thoroughly.

### Definition of Done
- [ ] Swagger UI accessible.
- [ ] OpenAPI spec includes all endpoints and query params.
- [ ] No functional endpoint behavior changed.

## 6) Milestones & Sequencing

**Milestone 1: Listing V2 foundation (KAN-51)**
- Rationale: unlocks scalable listing; sets pattern for validation/error handling used elsewhere.
- Dependencies: none.

**Milestone 2: Data enrichment + targeted endpoints (KAN-52, KAN-54)**
- Add `dueDate` and `description` fields; add overdue + patch.
- Rationale: schema changes can be combined and tested together to reduce churn.

**Milestone 3: Bulk productivity endpoints (KAN-53)**
- Depends on established error handling/DTO patterns from earlier milestones.

**Milestone 4: Documentation (KAN-55)**
- Rationale: document the final API surface once endpoints stabilize.

## 7) Risks & Mitigations

- **Risk: Breaking change in `GET /api/todos` response** if pagination returns wrapper always.
  - Mitigation: only return paginated structure when `page/size` params supplied.
- **Risk: Hibernate auto-DDL differences** (column naming, date types) across environments.
  - Mitigation: validate with H2 runtime; keep fields nullable; consider adopting Flyway later.
- **Risk: Inconsistent error codes** due to current RuntimeException usage.
  - Mitigation: introduce centralized exception mapping via `@ControllerAdvice` (planned conceptually).
- **Risk: Large bulk requests** causing performance issues.
  - Mitigation: add max IDs limit and size cap (open decision); add integration tests for boundary cases.
- **Risk: Swagger UI exposure** in prod.
  - Mitigation: gate by Spring profile/property.

## 8) QA / Validation Strategy

- Environments:
  - Local dev run using `./mvnw spring-boot:run` and H2 in-memory.
  - Container validation using `docker build` + `docker run -p 8080:8080`.
- Test data:
  - Seed by calling POST endpoints during tests; avoid relying on preloaded SQL (none present).
- Smoke checks:
  - `GET /api/todos` returns 200.
  - `POST /api/todos` creates a record.
  - New endpoints respond as expected (`/overdue`, `/bulk`, `/swagger-ui`).

## 9) Release / Deployment Notes

- No CI config; recommend adding a pipeline later (out of scope) to run `mvn test`.
- Docker image build continues to run `mvn clean package`; adding springdoc dependency will increase build time slightly.
- Observability/logging: none explicit; for validation, rely on Spring Boot logs and HTTP status checks.

## 10) Open Decisions

- Whether to cap `size` for pagination and max IDs for bulk endpoints (to prevent abuse).
- Whether Swagger UI should be enabled only for a `dev` profile.
- Whether to return Spring `Page<Todo>` vs a custom pagination DTO when paginating.
- Whether to adopt `JpaSpecificationExecutor` early for flexible filtering or stay with derived methods.
