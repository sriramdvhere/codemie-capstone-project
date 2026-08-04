# Implementation Plan for KAN-61 to KAN-65

Date: 2026-08-04

## 1. Title + Date
**Implementation Plan: Todo API Enhancements (KAN-61…KAN-65)**  
**Date:** 2026-08-04

## 2. Executive Summary
- Repository is a small Spring Boot 3.4.1 REST API backed by Spring Data JPA + in-memory H2 (runtime) with a single `Todo` entity.
- Current API supports: list all todos, create, delete, and one-way “mark completed=true”.
- KAN-61 adds optional filtering (`completed`, `q`) and paging/sorting to `GET /api/todos` while preserving current default behavior.
- KAN-62 adds a new partial update endpoint to rename a todo via `PATCH /api/todos/{id}`.
- KAN-63 adds a new endpoint to set completion state true/false, while keeping existing `/completed` endpoint unchanged.
- KAN-64 introduces OpenAPI documentation and Swagger UI (likely via springdoc) without changing runtime behavior.
- KAN-65 introduces Actuator health endpoint(s) for container orchestration; exposure should remain limited to `health` (and optionally `info`).
- Plan favors backward compatibility, minimal surface area changes, and incremental deliverables.
- Testing emphasis: controller/service tests via Spring Boot Test + MockMvc; contract checks for response shapes and status codes.

## 3. Current State Summary

### Repo structure
- Root
  - `pom.xml` (Spring Boot + dependencies)
  - `Dockerfile`
  - Maven wrapper: `mvnw`, `mvnw.cmd`
  - `src/main/java` application code
  - `src/test/java` basic context test

### Runtime/stack, frameworks, tooling (evidenced)
- Java 17 (`pom.xml` `<java.version>17</java.version>`)
- Spring Boot 3.4.1 (`pom.xml` parent)
- Spring Web (`spring-boot-starter-web`)
- Spring Data JPA (`spring-boot-starter-data-jpa`)
- H2 database runtime (`com.h2database:h2`)
- Testing: `spring-boot-starter-test`
- Docker image builds jar via Maven and runs on OpenJDK 17 slim (`Dockerfile`).

### Key domains/modules
- Todo domain
  - Entity: `src/main/java/com/sriram/my/todo/app/model/Todo.java` (fields: `id`, `title`, `completed`)
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (extends `JpaRepository<Todo, Long>`)
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`

### Existing APIs / data flows
- `GET /api/todos` → `TodoController.getAllTodos()` → `TodoService.getAllTodos()` → `TodoRepository.findAll()`
- `POST /api/todos` → `saveTodo()` → `TodoRepository.save(todo)`
- `DELETE /api/todos/{id}` → `deleteTodo(id)` → `TodoRepository.deleteById(id)`
- `PUT /api/todos/{id}/completed` → `TodoService.updateTodo(id)` → loads todo or throws `RuntimeException`, sets `completed=true`, saves.

**Notable behavior gaps:**
- The controller returns `void` for delete and completion endpoints; completion service returns `Todo` but controller discards it.
- Error handling is default Spring behavior; `RuntimeException` likely becomes HTTP 500 (no `@ControllerAdvice` evident in repo).

### Deployment approach (if present)
- Dockerfile builds jar (`mvn clean package`) and runs it on port 8080.
- No CI workflow files are present in repository root (not observed in listing).

## 4. Jira Story Breakdown

> Stories provided in prompt; Jira is not queried. The plan maps story intent to current modules by path.

### KAN-61 — Add filtering + pagination + sorting to Todo list API (without changing default behavior)
- **Description:** Add optional query params on `GET /api/todos`: `completed`, `q` (title contains, case-insensitive), `page`, `size`, `sort`.
- **Acceptance criteria:**
  - `completed=true` filters.
  - `q=` filters by title substring, case-insensitive.
  - `page/size/sort` returns paged results.
  - No params preserves current behavior (full list, same shape/semantics).
  - Invalid page/size returns 400 with helpful validation message.
- **Likely modules:**
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
  - Potentially add new repository methods/specifications (conceptually).

### KAN-62 — Add Todo “update title” endpoint (partial update)
- **Description:** Add `PATCH /api/todos/{id}` body `{ "title": "New title" }` updating only title.
- **Acceptance criteria:**
  - Non-empty title updates only title.
  - Missing id → 404 with clear error message.
  - Missing/blank title → 400.
  - Existing endpoints unchanged.
- **Likely modules:**
  - `TodoController.java`, `TodoService.java`, `TodoRepository.java`, `Todo.java`.

### KAN-63 — Add “toggle completion” endpoint (complete/uncomplete) (keep current complete endpoint unchanged)
- **Description:** Add `PUT /api/todos/{id}/completion` with `{ "completed": true|false }`.
- **Acceptance criteria:**
  - Sets completion true/false.
  - Not found → 404.
  - Existing `/completed` remains setting true.
- **Likely modules:**
  - `TodoController.java`, `TodoService.java`, `TodoRepository.java`.

### KAN-64 — Add API documentation via OpenAPI/Swagger UI
- **Description:** Add OpenAPI docs and Swagger UI endpoints; document existing + new endpoints.
- **Acceptance criteria:**
  - Swagger UI accessible (e.g., `/swagger-ui/index.html`).
  - OpenAPI JSON at `/v3/api-docs`.
  - No behavior changes.
- **Likely modules:**
  - `pom.xml` (dependency addition), controller annotations.

### KAN-65 — Add lightweight health endpoint (Actuator)
- **Description:** Add actuator and expose health endpoint (at least `/actuator/health`), limited exposure.
- **Acceptance criteria:**
  - `/actuator/health` returns 200 UP.
  - Expose only `health` (optionally `info`).
  - Todo API unchanged.
- **Likely modules:**
  - `pom.xml` (dependency addition)
  - `src/main/resources/application.properties` (management exposure config)
  - `Dockerfile` may optionally use healthcheck (but story doesn’t require updating Dockerfile).

## 5. Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Expected response shape for paginated `GET /api/todos` (list vs Spring `Page` wrapper) | `TodoController.java` shows `List<Todo>` return; no API docs present | Could break existing clients if response changes when paging params used | Keep **no-params** response identical (`List<Todo>`). For paging params, prefer returning Spring `Page<Todo>` only when paging is requested, or provide a separate endpoint if needed. Start with “when paging params present return Page” as additive behavior. | Review consumers / add contract tests; stakeholder confirmation on response contract |
| Error handling contract (404/400 JSON body format) | No `@ControllerAdvice` found in repo listing; service throws `RuntimeException` | AC requires 404/400 with helpful message; without consistent handler could be inconsistent | Plan includes adding a **central exception handler** (conceptually) returning a minimal error JSON `{message, timestamp, path}`; keep changes limited to new behaviors/endpoints | Verify with API tests; align with team standard/error format if exists |
| Validation framework usage (Jakarta validation dependencies) | `pom.xml` does not list `spring-boot-starter-validation` | Implementing 400 validation may require adding dependency and annotations | Add validation starter as needed; use `@Validated`, `@RequestParam` constraints, request DTO with `@NotBlank` | Run tests, ensure 400 responses; confirm dependency strategy |
| Search semantics for `q` (title only vs other fields) | Story says title; model only has `title` | Low | Implement only title contains, case-insensitive | Verify with AC tests |
| Sorting fields allowed | No documented contract | If unrestricted could allow sorting by any entity field; if restricted may reject some inputs | Allow Spring Data default sort on entity fields; document in OpenAPI; optionally whitelist `id,title,completed` in controller validation if needed (reversible) | Confirm desired restrictions with team; add tests |
| Actuator endpoint exposure and security posture | No Spring Security dependency found | Exposing actuator endpoints beyond health may leak info | Expose only `health` (and optionally `info`) via properties; no auth changes unless security exists later | Validate `/actuator` surface area in running app |
| Swagger UI path | Depends on springdoc version and configuration | Low | Use springdoc default (`/swagger-ui/index.html`, `/v3/api-docs`) and document in README later (not in scope) | Run locally and confirm URLs |

## 6. Implementation Plan (Story-by-Story)

### Sizing method
- **Story Points (SP)**: 1 = very small (few files, minimal logic), 2 = small, 3 = medium, 5 = large for this repo size.

---

### KAN-61 — Filtering + pagination + sorting for `GET /api/todos`

**Objective**
- Add optional query parameters to list endpoint while keeping default behavior unchanged.

**Proposed Approach**
- Update `TodoController.getAllTodos()` to accept optional `@RequestParam`s: `completed`, `q`, `page`, `size`, `sort`.
- Preserve current behavior when **all params absent** by calling existing `TodoService.getAllTodos()`.
- When any of the filtering/paging params are present, route to a new service method (conceptual): `searchTodos(completed, q, pageable/sort)`.
- Implement repository querying using Spring Data:
  - Option A (minimal): add derived query methods (e.g., `findByCompleted`, `findByTitleContainingIgnoreCase`, combined variants) + paging variants.
  - Option B (more scalable): add `JpaSpecificationExecutor<Todo>` to repository and build a `Specification<Todo>` for `completed` and `q`.
  - Conservative decision: use **Specification** approach to avoid combinatorial methods; can be introduced without altering existing `findAll()` usage.
- Add request param validation:
  - `page >= 0`, `size > 0`.
  - Invalid numeric inputs naturally produce 400 from Spring binding; add an exception handler to make message “helpful”.

**Impacted Areas (file path hints)**
- Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (extend to support paging/specifications)
- Potential new package for specs/DTOs/exceptions (paths TBD; keep under `com.sriram.my.todo.app`)

**Data model / API changes (conceptual only)**
- No DB schema changes.
- API:
  - Existing: `GET /api/todos` returns `List<Todo>`.
  - Additive: `GET /api/todos` with paging params may return a paginated envelope (e.g., Spring `Page<Todo>` JSON) **only when requested** (see Unknowns).

**UI/UX impacts**
- None in repo (no frontend found).

**Integration points / external dependencies**
- Spring Data pageable/sort types.

**Security / privacy / compliance considerations**
- Ensure `sort` does not allow SQL injection; Spring Data sort uses property names, still consider whitelisting.
- Avoid exposing internal stack traces in error responses.

**Testing plan**
- Unit/service tests:
  - Search by `completed` true/false returns correct set.
  - Search by `q` matches case-insensitive substring.
- Integration/controller tests (MockMvc):
  - `GET /api/todos` no params returns list identical in shape (array) and includes all seeded records.
  - `GET /api/todos?page=0&size=1&sort=id,desc` returns expected ordering and size.
  - Invalid `page=-1` or `size=0` returns 400 with message.

**Rollout strategy**
- Backward compatible; no-params behavior unchanged.
- Consider adding a feature flag property (e.g., `todo.api.list.query.enabled=true`) if risk is high; default true in dev.

**Effort estimate**: 5 SP

**Definition of Done checklist**
- [ ] No-params response unchanged (shape + semantics).
- [ ] Optional params documented and tested.
- [ ] 400 errors returned for invalid page/size.
- [ ] No regression in existing endpoints.

---

### KAN-62 — PATCH endpoint to update Todo title

**Objective**
- Provide a safe, minimal endpoint to update only a todo’s title.

**Proposed Approach**
- Add controller method `@PatchMapping("/{id}")`.
- Use a small request DTO (conceptual) `UpdateTodoTitleRequest { title }` with validation `@NotBlank`.
- Service method: load by id, set title, save.
- Not found should return 404 (introduce specific exception like `TodoNotFoundException` and map to 404 in a controller advice).

**Impacted Areas**
- `TodoController.java`
- `TodoService.java`
- `Todo.java` (no schema change; possibly add validation annotations on title later, but not required)
- Add exception handling module (conceptual)

**Data model / API changes (conceptual only)**
- New endpoint: `PATCH /api/todos/{id}`
- Request: `{ "title": "..." }`
- Response: could return updated `Todo` or `204 No Content`. Story does not specify; conservative choice: return updated `Todo` for client convenience, but record as open decision.

**UI/UX impacts**
- None in repo.

**Integration points / external dependencies**
- Jakarta Bean Validation (may require `spring-boot-starter-validation`).

**Security / privacy / compliance considerations**
- Validate input length if needed (unknown). Avoid accepting excessively large payloads (optional).

**Testing plan**
- MockMvc:
  - PATCH with valid title updates title and leaves `completed` unchanged.
  - PATCH with blank title returns 400.
  - PATCH unknown id returns 404.

**Rollout strategy**
- Additive endpoint; no breaking changes.

**Effort estimate**: 3 SP

**Definition of Done**
- [ ] Endpoint exists and meets 400/404 requirements.
- [ ] Existing flows unaffected.

---

### KAN-63 — Endpoint to set completion state true/false

**Objective**
- Allow undo/uncomplete while keeping existing `/completed` endpoint unchanged.

**Proposed Approach**
- Add controller method `@PutMapping("/{id}/completion")` accepting body `{ completed: boolean }` via request DTO.
- Service method: load by id, set `completed` to provided value, save.
- Keep existing `updateTodo(id)` used by `/completed` endpoint as-is (still sets true).

**Impacted Areas**
- `TodoController.java`
- `TodoService.java`
- Exception handling (404)

**Data model / API changes (conceptual only)**
- New endpoint `PUT /api/todos/{id}/completion`.
- No DB schema changes.

**UI/UX impacts**
- None.

**Integration points / external dependencies**
- None beyond Spring MVC.

**Security / privacy / compliance considerations**
- Ensure request body requires explicit boolean; handle missing field as 400.

**Testing plan**
- MockMvc:
  - Set to false flips completed to false.
  - Set to true flips to true.
  - Unknown id returns 404.
  - Ensure `/completed` still sets true.

**Rollout strategy**
- Additive endpoint; no migration.

**Effort estimate**: 2 SP

**Definition of Done**
- [ ] New endpoint works for both true/false.
- [ ] Existing `/completed` endpoint unchanged.

---

### KAN-64 — OpenAPI/Swagger UI docs

**Objective**
- Provide interactive docs for developers without changing API behavior.

**Proposed Approach**
- Add springdoc OpenAPI dependency in `pom.xml` (exact artifact/version to align with Spring Boot 3.4.1; typically `org.springdoc:springdoc-openapi-starter-webmvc-ui`).
- Annotate controller methods and DTOs as needed:
  - Endpoint descriptions, parameter docs for `completed/q/page/size/sort`, and request bodies for PATCH/PUT completion.
- Ensure OpenAPI endpoints available:
  - `/v3/api-docs`
  - `/swagger-ui/index.html`

**Impacted Areas**
- `pom.xml`
- Potentially `TodoController.java` and request DTOs for schema names.

**Data model / API changes (conceptual only)**
- No API behavior change; only new documentation endpoints.

**UI/UX impacts**
- Swagger UI web UI.

**Integration points / external dependencies**
- springdoc library.

**Security / privacy / compliance considerations**
- Ensure swagger endpoints are acceptable in target environment; if not, provide config to disable in prod (feature flag via properties).

**Testing plan**
- Smoke test:
  - GET `/v3/api-docs` returns 200 and contains `/api/todos` paths.
  - GET `/swagger-ui/index.html` returns 200.

**Rollout strategy**
- Additive; optionally controlled by property `springdoc.api-docs.enabled` / `springdoc.swagger-ui.enabled` in prod.

**Effort estimate**: 2 SP

**Definition of Done**
- [ ] OpenAPI JSON accessible.
- [ ] Swagger UI accessible.
- [ ] Docs reflect current endpoints.

---

### KAN-65 — Actuator health endpoint

**Objective**
- Provide `/actuator/health` for readiness/liveness.

**Proposed Approach**
- Add `spring-boot-starter-actuator` dependency.
- Configure `application.properties` to expose only health/info, e.g.:
  - `management.endpoints.web.exposure.include=health,info`
  - Optionally `management.endpoint.health.probes.enabled=true` (if desired/available) and readiness/liveness groups (open decision).
- Verify it does not conflict with `/api/*`.

**Impacted Areas**
- `pom.xml`
- `src/main/resources/application.properties`

**Data model / API changes (conceptual only)**
- Adds `/actuator/health` (and potentially `/actuator/info`).

**UI/UX impacts**
- None.

**Integration points / external dependencies**
- Platform/orchestrator checks (Docker/K8s) can call actuator.

**Security / privacy / compliance considerations**
- Limit exposure to avoid leaking env/config.

**Testing plan**
- Integration test (SpringBootTest + TestRestTemplate/MockMvc):
  - `/actuator/health` returns 200 and JSON contains `status":"UP"`.

**Rollout strategy**
- Additive; safe default exposure.

**Effort estimate**: 1 SP

**Definition of Done**
- [ ] `/actuator/health` accessible and returns UP.
- [ ] Only intended endpoints exposed.

## 7. Milestones & Sequencing

1. **Milestone A: Core API enhancements (KAN-62, KAN-63)**
   - Rationale: small, additive endpoints; establishes exception handling + validation pattern that KAN-61 can reuse.
2. **Milestone B: List endpoint query capabilities (KAN-61)**
   - Rationale: potentially larger change; depends on validation/exception handling decisions.
3. **Milestone C: Developer & ops enablement (KAN-64, KAN-65)**
   - Rationale: documentation and health endpoints can be added after contracts are stable; low risk and standalone.

## 8. Risks & Mitigations
- **Risk:** Changing list endpoint response shape may break clients.
  - **Mitigation:** Keep no-params response identical; gate paged response behind presence of paging params; document clearly; add contract tests.
- **Risk:** Lack of existing error-handling standards causes inconsistent 400/404 payloads.
  - **Mitigation:** Introduce a minimal centralized error response format and test it (open decision).
- **Risk:** Sorting by arbitrary fields could lead to unexpected behavior.
  - **Mitigation:** Document supported fields and optionally whitelist.
- **Risk:** Exposing Swagger/Actuator in production may be undesirable.
  - **Mitigation:** Provide property-based enable/disable and minimal actuator exposure.

## 9. QA / Validation Strategy
- Local dev: run with `./mvnw spring-boot:run`.
- Use in-memory H2; create seed data via API calls during tests.
- Smoke checks:
  - Existing endpoints still behave as before.
  - New endpoints return expected status codes.
  - `/v3/api-docs`, `/swagger-ui/index.html`, `/actuator/health` reachable.

## 10. Release / Deployment Notes
- Docker build remains: `mvn clean package` inside Dockerfile.
- Adding new dependencies (springdoc/actuator/validation) increases jar size slightly; no runtime port changes.
- Observability: actuator health enables platform checks; consider logging of invalid params (avoid PII; title content may be user data).

## 11. Open Decisions
- For KAN-61, what is the desired response format when paging params are used: `List<Todo>` (drop metadata) vs `Page<Todo>` (metadata) vs custom envelope? Current AC doesn’t specify.
- For KAN-62/KAN-63, should endpoints return updated `Todo` (200) or no content (204)? Current endpoints often return `void`.
- Should there be a consistent JSON error response schema across endpoints (and what should it be)?
- Should actuator readiness/liveness probes be configured beyond `/actuator/health` (e.g., groups), given current deployment targets?
