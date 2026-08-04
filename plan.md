# Implementation Plan for Jira Stories (KAN-71 to KAN-75)

**Date:** 2026-08-04

## Executive Summary

- Deliver 5 additive, backwards-compatible API enhancements to the existing Spring Boot Todo API.
- Keep existing endpoints/semantics intact (`GET /api/todos`, `POST /api/todos`, `DELETE /api/todos/{id}`, `PUT /api/todos/{id}/completed`).
- Introduce optional `dueDate` and `priority` fields on `Todo`, persisted via JPA/Hibernate to the in-memory H2 DB.
- Add new read endpoints for urgency workflows: `/api/todos/overdue`, `/api/todos/due-soon?days=N`, plus optional `priority` query filtering on `GET /api/todos`.
- Add `PATCH /api/todos/{id}` for partial updates (title, and optionally dueDate/priority if implemented).
- Add a separate `/api/todos/search` endpoint supporting pagination and case-insensitive title search to avoid changing current list behavior.
- Add bulk operations endpoints for complete/delete with a response that reports processed vs not found IDs.
- Add health/info endpoints via Spring Boot Actuator; optionally add OpenAPI/Swagger for discoverability.
- Add automated tests for new behaviors and regression coverage to ensure non-breaking changes.

## Current State Summary

### Repo structure

- `pom.xml` (Spring Boot Maven project)
- `src/main/java/...` application code
  - `src/main/java/com/sriram/my/ToDoApplication.java` (Spring Boot entry point)
  - `src/main/java/com/sriram/my/todo/app/` (Todo domain)
    - `controller/TodoController.java`
    - `service/TodoService.java`
    - `repository/TodoRepository.java`
    - `model/Todo.java`
- `src/main/resources/application.properties` (H2 + JPA config)
- `Dockerfile` (build jar with Maven, run on OpenJDK 17)
- Tests: `src/test/java/com/example/demo/ToDoApplicationTests.java` (context load only)

### Runtime/stack, frameworks, tooling (evidenced)

- Java 17 (`pom.xml` property `java.version=17`)
- Spring Boot 3.4.1 (`pom.xml` parent)
- Spring Web + Spring Data JPA (`spring-boot-starter-web`, `spring-boot-starter-data-jpa`)
- H2 in-memory DB runtime (`com.h2database:h2`, `application.properties` uses `jdbc:h2:mem:testdb`)
- Testing: Spring Boot Starter Test (JUnit 5)
- Containerization: `Dockerfile` builds `target/*.jar`

### Key domains/modules

- **Todo** domain model: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- **HTTP API**: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- **Business/service layer**: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- **Persistence**: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` extends `JpaRepository<Todo, Long>`

### Existing APIs / data flows

- `GET /api/todos` → `TodoController#getAllTodos()` → `TodoService#getAllTodos()` → `TodoRepository#findAll()`
- `POST /api/todos` → `TodoController#createTodo()` → `TodoService#saveTodo()` → `TodoRepository#save()`
- `DELETE /api/todos/{id}` → `TodoController#deleteTodo()` → `TodoService#deleteTodo()` → `TodoRepository#deleteById()`
- `PUT /api/todos/{id}/completed` → `TodoController#updateTodo()` → `TodoService#updateTodo()` sets `completed=true` and saves

### Deployment approach (if present)

- Docker image builds the jar (`mvn clean package`) and runs it on port 8080 (`Dockerfile`, `EXPOSE 8080`).

## Jira Story Breakdown

> Source: Provided Jira story text in conversation.

### KAN-71 — Add due dates + priority to Todos with new filtered endpoints

- **Description (condensed):** Add optional `dueDate` and `priority` to `Todo`, persist them, and add additive filter endpoints:
  - `GET /api/todos/overdue` (not completed, dueDate < today)
  - `GET /api/todos/due-soon?days=N` (not completed, dueDate within next N days inclusive)
  - `GET /api/todos?priority=HIGH|MEDIUM|LOW` (query param optional; absent behaves as before)
- **Acceptance criteria:**
  - Entity includes nullable `dueDate` and `priority` persisted.
  - Create accepts payloads with/without new fields; old payloads still work.
  - New endpoints return correct subsets.
  - `GET /api/todos` without query params unchanged.
  - Automated tests cover filters and regressions.
- **Mapping to repo:**
  - Model: `src/main/java/com/sriram/my/todo/app/model/Todo.java`
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

### KAN-72 — Add partial update endpoint to edit Todo title and optional metadata

- **Description (condensed):** Add `PATCH /api/todos/{id}` supporting partial updates (at minimum `title`; optionally `dueDate`/`priority` if added in KAN-71).
- **Acceptance criteria:**
  - PATCH accepts subset of fields and updates only provided fields.
  - 404 when id not found.
  - Existing endpoints unchanged.
  - Tests validate partial update + completion endpoint unchanged.
- **Mapping to repo:**
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

### KAN-73 — Add search + pagination endpoints for Todos (non-breaking)

- **Description (condensed):** Add `GET /api/todos/search?q=...&page=...&size=...` returning paginated results; keep `GET /api/todos` default behavior unchanged.
- **Acceptance criteria:**
  - Case-insensitive contains match on title.
  - Supports paging (`page`,`size`) and returns paginated structure.
  - Legacy list unchanged when no query params.
  - Tests cover search, pagination metadata, and legacy list unchanged.
- **Mapping to repo:**
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`

### KAN-74 — Add bulk operations API for completing and deleting multiple Todos

- **Description (condensed):** Add endpoints:
  - `PUT /api/todos/bulk/completed` body `{ids:[...]}` sets completed true
  - `DELETE /api/todos/bulk` body `{ids:[...]}` deletes
  - Return summary `{processedIds, notFoundIds}` (names per story)
- **Acceptance criteria:**
  - Mixed existing/non-existing IDs handled; summary includes both.
  - Empty/missing ids returns 400 with clear message.
  - Existing endpoints unchanged.
  - Tests validate behavior.
- **Mapping to repo:**
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

### KAN-75 — Add health/info endpoints and optional OpenAPI docs for the Todo API

- **Description (condensed):** Add Spring Boot Actuator endpoints `/actuator/health` and `/actuator/info`; optionally add OpenAPI/Swagger UI.
- **Acceptance criteria:**
  - Health returns UP.
  - Info returns at least app name/version.
  - Business endpoints unchanged.
  - If Swagger added, UI loads and lists endpoints.
  - Minimal smoke test.
- **Mapping to repo:**
  - Maven deps: `pom.xml`
  - Config: `src/main/resources/application.properties`

## Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Whether DB schema migrations tool exists (Flyway/Liquibase) | `pom.xml` (no Flyway/Liquibase deps), repo root | If migrations expected, relying on Hibernate auto-DDL may be insufficient | Plan to rely on Hibernate auto schema update for dev/H2; keep changes additive and nullable | Confirm desired migration approach; add Flyway/Liquibase later if required |
| How errors are currently serialized (problem+json vs default) | `TodoController.java`, `TodoService.java` (throws `RuntimeException`), no `@ControllerAdvice` found | 404/400 shape could differ from expectations | Keep error handling minimal: prefer returning `ResponseEntity` for PATCH not-found; do not redesign global error handling | Add contract tests; stakeholder review of error format |
| Priority representation (enum vs string) | `Todo.java` only has `title`, `completed` | Wrong choice could break clients or persistence | Use a Java enum persisted as string (`@Enumerated(EnumType.STRING)`) for constrained values; keep nullable | Confirm client expectations; add mapping if string needed |
| Due date timezone semantics ("today" definition) | No date handling code currently | Off-by-one day in some timezones | Use server-local `LocalDate.now()` for comparisons; store `LocalDate` for dueDate | Validate with product owner; add clock injection if needed |
| Pagination response contract for `/search` | No paging endpoints exist | Clients may expect a specific DTO | Prefer Spring Data `Page<Todo>` return (most standard); can later wrap in DTO without breaking if endpoint is new | Confirm with consumers; add API doc examples |
| Bulk delete request body with HTTP DELETE support across clients | No bulk endpoints exist | Some clients/proxies don’t support bodies on DELETE | Provide `POST /api/todos/bulk/delete` as alternative under a feature flag if needed; but start with story’s `DELETE` + body | Validate in integration environment; document curl examples |
| Whether Swagger/OpenAPI is desired/allowed | `pom.xml` has no openapi deps | Dependency addition might be unwanted | Make OpenAPI optional: add in separate milestone; actuator first | Stakeholder sign-off; security review |
| Security requirements for actuator endpoints | No Spring Security dependencies | Exposing actuator publicly may be undesirable | Expose only `health` and `info` (not `env`, `beans`, etc.) and consider disabling in prod by config | Confirm deployment environment expectations |
| API versioning policy | Current paths are unversioned (`/api/todos`) | Future breaking changes harder | Keep additive endpoints only; no versioning introduced in these stories | Document in plan; revisit if future breaking changes occur |

## Implementation Plan (Story-by-Story)

### Sizing method

- **Story Points (SP)**: 1 (tiny) / 2 (small) / 3 (medium) / 5 (large) / 8 (very large).
- Estimates assume a small Spring Boot codebase with minimal existing test coverage.

---

### KAN-71 — Due dates + priority + filtered endpoints

**Objective**
- Add optional due date and priority to todos and enable urgency filtering without breaking existing API behaviors.

**Proposed Approach**
- Extend `Todo` entity with:
  - `dueDate` as `java.time.LocalDate` (nullable)
  - `priority` as a new enum (nullable) persisted as string
- Ensure `POST /api/todos` continues to work when clients omit these fields.
- Add new controller methods for:
  - `/overdue`
  - `/due-soon` with `days` param (validate days >= 0)
  - Extend `GET /api/todos` to accept optional `priority` param; when missing, call current `getAllTodos()` path.
- Implement repository queries as Spring Data derived queries or `@Query` methods:
  - `findByCompletedFalseAndDueDateBefore(...)`
  - `findByCompletedFalseAndDueDateBetween(...)`
  - `findByPriority(...)` (when priority filter used)

**Impacted Areas**
- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`

**Data model / API changes (conceptual only)**
- Add columns to `todo` table: `due_date` (DATE), `priority` (VARCHAR).
- Response payloads from existing endpoints will include the new fields when present (Jackson default serialization).

**UI/UX impacts**
- None in repo (no frontend present). If any external client exists, it may optionally show/edit new fields.

**Integration points / external dependencies**
- None beyond H2/JPA.

**Security / privacy / compliance considerations**
- No PII expected in current model. Ensure no sensitive info in actuator info (KAN-75).

**Testing plan**
- Unit tests:
  - Repository query methods with in-memory DB (Spring Boot test slice or full context).
- Integration tests:
  - Controller tests using `MockMvc` verifying:
    - existing `GET /api/todos` unchanged when no `priority`
    - `/overdue` and `/due-soon` filters
    - `POST /api/todos` accepts old payloads

**Rollout strategy**
- Additive fields are nullable, minimizing migration risk.
- Endpoints are additive; optional query param keeps old behavior.

**Effort estimate**
- **5 SP** (entity + queries + endpoints + tests).

**Definition of Done checklist**
- [ ] Todo entity has new nullable fields persisted.
- [ ] New endpoints implemented and documented in plan.
- [ ] `GET /api/todos` without params unchanged.
- [ ] Tests for overdue/due-soon/priority and regression.

---

### KAN-72 — PATCH partial update

**Objective**
- Allow updating a todo without delete/recreate via a partial update endpoint.

**Proposed Approach**
- Add `PATCH /api/todos/{id}`.
- Define a small request DTO (conceptually) such as `TodoPatchRequest` with nullable fields (title, dueDate, priority).
  - Decision: prefer a DTO rather than reusing `Todo` entity to avoid accidental overwrites of unspecified fields.
- In service:
  - Load todo by id; if not found return 404 (controller returns `ResponseEntity.notFound()` or throws a dedicated exception handled locally).
  - Apply only non-null fields.

**Impacted Areas**
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- Potentially new DTO class under `.../model` or a `dto` package (package structure not currently present; keep minimal).

**Data model / API changes (conceptual only)**
- No schema change beyond KAN-71.
- New endpoint contract:
  - Request: JSON with subset of supported fields.
  - Response: either updated `Todo` or empty 204. (Unknown; prefer returning updated `Todo` for visibility; reversible since endpoint is new.)

**UI/UX impacts**
- None in repo.

**Integration points / external dependencies**
- None.

**Security / privacy / compliance considerations**
- Validate inputs (e.g., title length) if constraints exist; currently none are defined—keep minimal.

**Testing plan**
- Integration tests:
  - PATCH with only title updates title, preserves completed.
  - PATCH with unknown id returns 404.
  - Regression: `PUT /{id}/completed` still marks completed true.

**Rollout strategy**
- Additive endpoint; no behavior change to existing endpoints.

**Effort estimate**
- **3 SP**.

**Definition of Done checklist**
- [ ] PATCH endpoint exists and is partial (non-null fields only).
- [ ] 404 returned for missing id.
- [ ] Tests for partial updates and regressions.

---

### KAN-73 — Search + pagination

**Objective**
- Provide scalable retrieval with search and paging without changing existing list endpoint semantics.

**Proposed Approach**
- Add `GET /api/todos/search` endpoint.
- Use Spring Data paging (`Pageable`) and a repository method like:
  - `Page<Todo> findByTitleContainingIgnoreCase(String q, Pageable pageable)`
- Keep `GET /api/todos` returning `List<Todo>` with full list.

**Impacted Areas**
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`

**Data model / API changes (conceptual only)**
- No schema change.
- New response type for `/search`:
  - Prefer returning Spring’s `Page<Todo>` JSON (content + pageable + total elements).

**UI/UX impacts**
- None in repo.

**Integration points / external dependencies**
- None.

**Security / privacy / compliance considerations**
- Avoid unbounded `size` if needed; currently no policy—set a conservative max in controller/service (decision can be added later).

**Testing plan**
- Integration tests:
  - Search matches are case-insensitive and substring-based.
  - Pagination returns correct `totalElements`, `totalPages`, and `content` size.
  - Regression: `GET /api/todos` unchanged.

**Rollout strategy**
- New endpoint only.

**Effort estimate**
- **3 SP**.

**Definition of Done checklist**
- [ ] `/api/todos/search` implemented with q/page/size.
- [ ] Tests for search + pagination.
- [ ] Legacy list behavior unchanged.

---

### KAN-74 — Bulk operations (complete + delete)

**Objective**
- Reduce client chatter by allowing batch completion/deletion with clear reporting.

**Proposed Approach**
- Create request body DTO `{ ids: List<Long> }` with validation: non-null, non-empty.
- Implement:
  - `PUT /api/todos/bulk/completed`: for each id, if exists set `completed=true`, track processed/notFound.
  - `DELETE /api/todos/bulk`: delete all existing IDs, track deleted/notFound.
- Return summary DTO `{ processedIds: [...], notFoundIds: [...] }`.
  - For delete endpoint, the story calls them processedIds; interpret as deletedIds but keep key name as provided to satisfy AC.

**Impacted Areas**
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (may use `findAllById`, `deleteAllById`)

**Data model / API changes (conceptual only)**
- No schema change.

**UI/UX impacts**
- None in repo.

**Integration points / external dependencies**
- Potential HTTP client limitations for DELETE with body (noted in Unknowns). Consider optional POST alternative if needed later.

**Security / privacy / compliance considerations**
- Input validation to prevent accidental mass operations due to empty/null IDs.

**Testing plan**
- Integration tests:
  - Mixed IDs returns processed vs notFound correctly.
  - Empty/missing ids returns 400.
  - Regression: single-item endpoints still work.

**Rollout strategy**
- Additive endpoints.

**Effort estimate**
- **5 SP**.

**Definition of Done checklist**
- [ ] Bulk complete and bulk delete endpoints exist.
- [ ] Validation returns 400 for empty/missing ids.
- [ ] Summary response matches AC.
- [ ] Tests for mixed IDs and regressions.

---

### KAN-75 — Actuator health/info + optional OpenAPI

**Objective**
- Improve operability with health/info endpoints; optionally provide API docs.

**Proposed Approach**
- Add Spring Boot Actuator dependency and configure exposure to only `health` and `info`.
- Add `info.*` properties to `application.properties` (static, e.g., app name/version) or enable build info generation.
- Optional OpenAPI:
  - Add `springdoc-openapi-starter-webmvc-ui` dependency (version compatible with Spring Boot 3.4.x) and verify `/swagger-ui.html` (or `/swagger-ui/index.html`) loads.

**Impacted Areas**
- `pom.xml`
- `src/main/resources/application.properties`

**Data model / API changes (conceptual only)**
- None.

**UI/UX impacts**
- Swagger UI (if enabled) for developer experience.

**Integration points / external dependencies**
- Actuator endpoints may be scraped by monitoring systems if present (none in repo).

**Security / privacy / compliance considerations**
- Expose minimal actuator endpoints.
- Avoid exposing environment/config details.

**Testing plan**
- Smoke tests:
  - Context loads.
  - `/actuator/health` returns UP.
  - `/actuator/info` returns configured metadata.
  - If Swagger enabled: endpoint returns UI page (basic status 200).

**Rollout strategy**
- Enable actuator endpoints in all envs by config; consider disabling/locking down in production later.

**Effort estimate**
- **2 SP** (actuator only), **+2 SP** if OpenAPI added.

**Definition of Done checklist**
- [ ] `/actuator/health` and `/actuator/info` available.
- [ ] Minimal exposure configuration set.
- [ ] Smoke tests updated/added.
- [ ] (Optional) Swagger UI available.

## Milestones & Sequencing

1. **Milestone 1 — Data model + core filters (KAN-71)**
   - Foundation for dueDate/priority used by later PATCH.
2. **Milestone 2 — Editability (KAN-72)**
   - Builds on new fields (optional) and enables correcting todos.
3. **Milestone 3 — Scale/read improvements (KAN-73)**
   - Independent and low risk due to additive endpoint.
4. **Milestone 4 — Bulk operations (KAN-74)**
   - Independent but benefits from established DTO/validation patterns.
5. **Milestone 5 — Operability/docs (KAN-75)**
   - Low risk; can be shipped anytime; do last to reduce dependency churn.

## Risks & Mitigations

- **Risk:** Changing `GET /api/todos` behavior unintentionally.
  - **Mitigation:** Keep no-param path calling existing `getAllTodos()`; add regression test.
- **Risk:** Date comparison edge cases (timezone, inclusive ranges).
  - **Mitigation:** Use `LocalDate` and explicit inclusive comparisons; document “server-local today” decision.
- **Risk:** DELETE with body not supported in some environments.
  - **Mitigation:** Keep endpoint as requested but plan fallback POST alternative if integration fails.
- **Risk:** Actuator endpoints exposed publicly.
  - **Mitigation:** Limit exposure to health/info; keep sensitive endpoints disabled.
- **Risk:** Low existing test coverage.
  - **Mitigation:** Add integration tests around controller endpoints for all new behaviors.

## QA / Validation Strategy

- **Local dev validation**
  - Run `./mvnw test`.
  - Run app and manually curl new endpoints using H2 in-memory DB.
- **Test data needs (conceptual)**
  - Create todos with combinations of:
    - completed true/false
    - dueDate: past/today/future/null
    - priority: HIGH/MEDIUM/LOW/null
- **Smoke checks**
  - `GET /api/todos` still returns list.
  - `PUT /api/todos/{id}/completed` still sets completed true.
  - New endpoints return 200 and correct filtering.
  - Actuator health/info return 200.

## Release / Deployment Notes

- Build remains `mvn clean package` (Dockerfile uses this).
- If actuator/OpenAPI dependencies are added, Docker build should remain unchanged but jar size will increase.
- Observability:
  - No logging/metrics config is present; if actuator is enabled, health/info can be used by basic monitoring.

## Open Decisions

- Confirm whether API should return updated resource or 204 for PATCH.
- Confirm whether priority should be strict enum (reject invalid) or tolerant string (store as-is).
- Confirm whether bulk delete must remain `DELETE` with body or can be `POST`.
- Confirm whether Swagger/OpenAPI is desired in production or only for local/dev.
- Confirm desired error response format consistency across endpoints.
