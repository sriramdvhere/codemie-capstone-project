# Implementation Plan for Jira Stories (KAN-56 to KAN-60)

**Date:** 2026-08-04

## 1. Executive Summary

- This plan covers 5 additive API enhancements for a Spring Boot Todo application (filters/sorting, PATCH updates, due date/priority, bulk ops, stats).
- The current backend is a single Spring Boot service (Java 17, Spring Boot 3.4.1) using Spring Web + Spring Data JPA with an in-memory H2 database.
- Existing API is minimal: list all todos, create, delete by id, and mark completed (forces `completed=true`).
- Proposed work keeps backwards compatibility: existing endpoints and default list behavior remain unchanged when optional parameters are absent.
- Data model changes (due date/priority) will be designed as nullable/optional fields to avoid breaking existing payloads.
- Bulk operations will be introduced via a new endpoint returning an explicit summary for partial failures (e.g., not-found IDs), without changing existing single-item behavior.
- Stats endpoint will provide aggregated counts (total/completed/active) and optionally overdue metrics if/when `dueDate` exists.
- Testing will follow the existing test stack (spring-boot-starter-test) by adding unit/service tests and controller integration tests.
- Rollout will be incremental with feature toggles via configuration where risk exists (bulk, due date/priority, overdue stats), preserving non-breaking behavior.

## 2. Current State Summary

### Repo structure (as evidenced)

- `pom.xml` — Maven build; Spring Boot parent.
- `Dockerfile` — Multi-stage build (Maven build -> OpenJDK runtime).
- `src/main/java/com/sriram/my/todo/app/`
  - `controller/TodoController.java`
  - `service/TodoService.java`
  - `repository/TodoRepository.java`
  - `model/Todo.java`
- `src/main/resources/application.properties` — H2 in-memory configuration.
- `src/test/java/com/example/demo/ToDoApplicationTests.java` — context-load test (note package mismatch vs main code).

### Runtime/stack, frameworks, tooling (evidence)

- Java 17 (`pom.xml` property `java.version=17`).
- Spring Boot 3.4.1 (`spring-boot-starter-parent` version in `pom.xml`).
- Dependencies:
  - `spring-boot-starter-web`
  - `spring-boot-starter-data-jpa`
  - H2 (`com.h2database:h2` runtime)
  - `spring-boot-starter-test` test
- Container build/run:
  - `Dockerfile` uses Maven image to `mvn clean package` and runs jar on OpenJDK 17.

### Key domains/modules

- **Todo domain**: `Todo` entity with fields `id`, `title`, `completed`.
- **Controller**: REST endpoints at `/api/todos`.
- **Service**: orchestration + basic update logic.
- **Repository**: `TodoRepository extends JpaRepository<Todo, Long>`.

### Existing APIs / data flows (evidence)

From `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`:

- `GET /api/todos` → `TodoService.getAllTodos()` → `TodoRepository.findAll()`.
- `POST /api/todos` (body: Todo) → `TodoService.saveTodo(todo)` → `TodoRepository.save(todo)`.
- `DELETE /api/todos/{id}` → `TodoService.deleteTodo(id)` → `TodoRepository.deleteById(id)`.
- `PUT /api/todos/{id}/completed` → `TodoService.updateTodo(id)` which loads by id, sets `completed=true`, and saves.

No evidence of validation, error mapping, authentication/authorization, pagination, or API documentation.

### Deployment approach (evidence)

- Dockerized build defined (`Dockerfile`).
- DB is in-memory H2 per `application.properties`; persistence across restarts is not configured.

## 3. Jira Story Breakdown

> Jira stories provided in prompt; repository evidence confirms relevant modules and endpoints.

### KAN-56 — Add GET /api/todos query filters + sorting for completed status and title search

- **Description (from story):** Add optional query params `completed=true|false`, `q=<text>` title substring (case-insensitive), `sort=title|id`, `direction=asc|desc`. Default behavior unchanged if params absent.
- **Acceptance Criteria (from story):** As above; must remain non-breaking.
- **Likely mapping to code:**
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java` (`@GetMapping`)
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java` (`getAllTodos`)
  - Repository: `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java` (add finder methods / specs)

### KAN-57 — Add PATCH endpoint to update todo title and completed flag (partial update)

- **Description:** Add `PATCH /api/todos/{id}` to update optional `title` and/or `completed`. Keep `PUT /{id}/completed` unchanged.
- **Acceptance Criteria:** PATCH returns updated Todo; supports partial updates.
- **Mapping:**
  - Controller: `TodoController.java` add `@PatchMapping("/{id}")`
  - Service: `TodoService.java` add a partial update method using `findById` then set provided fields
  - Model: `Todo.java` fields already exist for title/completed

### KAN-58 — Add due date + priority to Todo model with new endpoints to set/clear them

- **Description:** Add nullable `dueDate` and `priority` (enum LOW|MEDIUM|HIGH) persisted with JPA. Add endpoints:
  - `PUT /api/todos/{id}/due-date` and `DELETE /api/todos/{id}/due-date`
  - `PUT /api/todos/{id}/priority` and `DELETE /api/todos/{id}/priority`
- **Acceptance Criteria:** Optional fields; existing endpoints continue to work.
- **Mapping:**
  - Model: `src/main/java/com/sriram/my/todo/app/model/Todo.java` (add fields)
  - Likely new enum: `src/main/java/com/sriram/my/todo/app/model/TodoPriority.java` (path tentative)
  - Controller: `TodoController.java`
  - Service/Repository: `TodoService.java`, `TodoRepository.java`
  - DB: H2 schema auto-generation is implied (no Flyway/Liquibase evidenced)

### KAN-59 — Add bulk operations endpoint for complete/delete multiple todos

- **Description:** Add `POST /api/todos/bulk` with body `{ "completeIds": [...], "deleteIds": [...] }` (either optional). Return a summary including counts and not-found IDs.
- **Acceptance Criteria:** Non-breaking; handle not-found IDs via response summary.
- **Mapping:**
  - Controller: `TodoController.java`
  - Service: `TodoService.java` (bulk orchestration)
  - Repository: `TodoRepository.java` (bulk reads/updates/deletes; possible use of `findAllById`, `deleteAllById`)
  - New DTO(s): likely under `.../model` or a new `.../dto` package (repo currently has no dto package).

### KAN-60 — Add lightweight stats endpoint for todo completion metrics

- **Description:** Add `GET /api/todos/stats` returning `{ total, completed, active }` and optionally overdue counts if due dates exist.
- **Acceptance Criteria:** Read-only; consistent counts.
- **Mapping:**
  - Controller: `TodoController.java`
  - Service: `TodoService.java`
  - Repository: `TodoRepository.java` (count queries)
  - If overdue: depends on `dueDate` from KAN-58.

## 4. Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Whether clients expect a stable ordering from current `GET /api/todos` | `TodoController.java`, `TodoService.java` uses `findAll()` | If clients rely on implicit DB order, adding sorting could change default results | Keep default path as exact `findAll()` when no query params present; only apply sorting when `sort` is provided | Compare production/client behavior (contract tests/logs) and verify order expectations with stakeholders |
| How errors are currently returned (404 vs 500) | `TodoService.updateTodo` throws `RuntimeException`; controller doesn’t handle it | New endpoints may create inconsistent error semantics | Keep existing semantics unless explicitly adding non-breaking improvements; where needed for new endpoints, return 404 only if controller already does so (not evidenced) → plan to keep simple and align with existing RuntimeException style | Verify API responses by running locally and inspecting responses; add integration tests to lock behavior |
| Date format for `dueDate` in request bodies | No existing date fields; no DTOs | Misinterpreted format could break clients | Prefer ISO-8601 date (`YYYY-MM-DD`) using `LocalDate` (standard Spring mapping). Keep endpoints additive and accept string; document in plan | Validate with sample requests in Postman/Swagger once agreed |
| Where to place request/response DTOs | Repo has only `model` package; no DTO conventions | Added DTOs in wrong place could cause maintainability issues | Create a small `dto` package under `com.sriram.my.todo.app` (reversible, minimal) | Review repo conventions and update architecture doc post-implementation |
| Transaction semantics for bulk endpoint (all-or-nothing vs best-effort) | No transactions indicated in service | Wrong semantics could surprise users | Best-effort with explicit summary (as AC mentions not-found reporting), avoid rolling back successful operations unless errors occur | Stakeholder review + add tests covering partial missing IDs |
| Whether to implement pagination | No mention in stories; `findAll()` currently returns all | Scope creep | Do not add pagination; keep minimal additive scope | Confirm future backlog needs; keep repository methods compatible with adding Pageable later |
| Whether priority should be an enum persisted as ordinal or string | No evidence | Persisting ordinal risks future enum reorder breaks | Use `@Enumerated(EnumType.STRING)` (reversible via migration later) | Verify DB schema after changes; add persistence test |
| Overdue definition for stats | Not specified | Wrong overdue count | Define overdue as `dueDate < today` and `completed=false` (conservative, common) but guard behind feature flag/config and/or only include overdue fields when dueDate exists | Stakeholder confirmation + integration test with fixed clock |

## 5. Implementation Plan (Story-by-Story)

### Sizing method

- **Story points (SP)** using Fibonacci-like scale: 1 (tiny), 2 (small), 3 (medium), 5 (large), 8 (very large).
- Estimates include design, tests, and documentation updates (conceptual), but exclude unrelated refactors.

---

### KAN-56 — Filters + search + sorting on `GET /api/todos`

**Objective**

Enable optional filtering by completion status, case-insensitive title substring search, and optional sorting, while keeping default behavior identical when no parameters are present.

**Proposed Approach**

- Update controller `getAllTodos()` signature to accept optional query parameters (`completed`, `q`, `sort`, `direction`).
- Route to a new service method (e.g., `getTodos(Optional<Boolean> completed, Optional<String> q, Optional<Sort> sort)`), while preserving existing `getAllTodos()` behavior when all params absent.
- Implement filtering/search/sort in repository via one of:
  - Derived query methods (e.g., `findByCompleted(Boolean, Sort)` + `findByTitleContainingIgnoreCase(String, Sort)` + combinations), or
  - A small custom query using `@Query` with optional parameters, or
  - `JpaSpecificationExecutor` + Specifications.

**Conservative decision:** Prefer `JpaSpecificationExecutor` to avoid combinatorial derived methods if multiple filters combine. However, repo currently only extends `JpaRepository`; adding `JpaSpecificationExecutor` is backward compatible.

**Impacted Areas (file paths)**

- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- (Optional) new spec/helper under `src/main/java/com/sriram/my/todo/app/repository/` or `.../service/`

**Data model / API changes (conceptual only)**

- API: add optional query params to `GET /api/todos`.
- Response remains `List<Todo>`.

**UI/UX impacts**

- None evidenced (no frontend in repo).

**Integration points / external dependencies**

- None.

**Security / privacy / compliance considerations**

- Ensure `q` is handled safely; avoid string concatenation in JPQL if using `@Query`.
- Consider max length for `q` to protect from extremely large inputs (validation decision can be deferred).

**Testing plan**

- Repository tests:
  - Verify case-insensitive title search.
  - Verify completed filter.
  - Verify combined filter (completed + q).
  - Verify sorting asc/desc.
- Controller integration tests (`@SpringBootTest` / `@AutoConfigureMockMvc`):
  - Default call with no params returns same set as `findAll()`.
  - Calls with each param set produce expected results.

**Rollout strategy**

- No migrations.
- Keep default behavior with zero params.
- If concerned about behavior drift, gate new filtering logic behind a config flag like `features.todos.query.enabled=true` default true in non-prod, then roll to prod (optional).

**Effort estimate:** 3 SP

**Definition of Done**

- [ ] Query params implemented and documented in `plan.md` scope notes.
- [ ] No breaking changes to existing clients.
- [ ] Tests cover filters, search, sorting, and default behavior.
- [ ] Code adheres to existing package structure and conventions.

---

### KAN-57 — `PATCH /api/todos/{id}` partial update

**Objective**

Add a partial update endpoint that can modify `title` and/or `completed` without replacing the full resource.

**Proposed Approach**

- Add a controller method `@PatchMapping("/{id}")`.
- Introduce a request DTO `TodoPatchRequest` with nullable fields `title` and `completed`.
- In service:
  - Load existing Todo by id.
  - If `title != null`, set it.
  - If `completed != null`, set it.
  - Save and return.
- Keep `PUT /{id}/completed` unchanged (still sets completed=true only).

**Impacted Areas**

- `TodoController.java`
- `TodoService.java`
- New DTO (suggested): `src/main/java/com/sriram/my/todo/app/dto/TodoPatchRequest.java`

**Data model / API changes (conceptual only)**

- New endpoint: `PATCH /api/todos/{id}`.
- Request: `{ "title": "..."?, "completed": true|false? }`
- Response: updated `Todo`.

**UI/UX impacts**

- None evidenced.

**Integration points**

- None.

**Security / privacy / compliance**

- Validate `title` length/non-null if provided (constraints not currently present; keep minimal).
- Avoid allowing PATCH to set `id` (DTO omits it).

**Testing plan**

- Service unit test: patch title only; patch completed only; patch both; patch with empty body (no changes) behavior (unknown—choose to return unchanged Todo).
- Controller integration test: 404/500 behavior consistency with existing update endpoint (validate actual behavior via tests).

**Rollout strategy**

- Add endpoint; no migrations.

**Effort estimate:** 2 SP

**Definition of Done**

- [ ] PATCH endpoint implemented with DTO.
- [ ] Existing endpoints unchanged.
- [ ] Tests cover partial update semantics.

---

### KAN-58 — Add `dueDate` + `priority` with set/clear endpoints

**Objective**

Extend Todo with optional planning metadata while preserving existing payload compatibility.

**Proposed Approach**

- Update `Todo` entity to include:
  - `dueDate` as `LocalDate` (nullable)
  - `priority` as enum `LOW|MEDIUM|HIGH` (nullable)
- Add new endpoints:
  - `PUT /api/todos/{id}/due-date` with request body carrying due date (DTO)
  - `DELETE /api/todos/{id}/due-date` to clear
  - `PUT /api/todos/{id}/priority` with request body carrying priority (DTO)
  - `DELETE /api/todos/{id}/priority` to clear
- In service:
  - Load Todo by id, set or clear the field, save and return.

**Impacted Areas**

- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- New enum (suggested): `src/main/java/com/sriram/my/todo/app/model/TodoPriority.java`
- `TodoController.java`
- `TodoService.java`
- Possibly `application.properties` if feature flags/config are added (plan only; code change not in this PR).

**Data model / API changes (conceptual only)**

- JPA schema update: new nullable columns.
- API additions:
  - Due date set/clear endpoints.
  - Priority set/clear endpoints.
- Existing endpoints keep accepting/returning Todo; new fields will appear in JSON responses once present (this is additive but could affect strict clients).

**Conservative decision:** Because response schema change may affect strict clients, consider returning the same `Todo` JSON but add feature flag to control serialization of new fields if needed. This is an optional risk mitigation.

**UI/UX impacts**

- None evidenced.

**Integration points**

- DB: H2 in-memory. No migration tooling evidenced; relies on Hibernate DDL auto.

**Security / privacy / compliance**

- No sensitive data.
- Validate enum values (Spring will reject invalid enum mapping; handle with 400).

**Testing plan**

- Persistence test: saving/loading Todo with dueDate/priority works.
- Controller tests:
  - Set due date then fetch list includes due date.
  - Clear due date.
  - Set/clear priority.
  - Invalid priority returns 400.

**Rollout strategy**

- Since DB is in-memory by default, schema changes are low risk.
- If later moved to persistent DB, introduce migrations (Flyway/Liquibase) as a future milestone; not in scope.
- Optional feature flag: `features.todos.metadata.enabled` default false in prod until validated.

**Effort estimate:** 5 SP

**Definition of Done**

- [ ] Todo entity updated with nullable fields.
- [ ] Endpoints exist for set/clear.
- [ ] Tests cover persistence and endpoints.
- [ ] Backwards-compatible behavior preserved.

---

### KAN-59 — Bulk operations endpoint

**Objective**

Provide a single-call mechanism to complete and/or delete multiple todos, returning a clear summary including missing IDs.

**Proposed Approach**

- Add `POST /api/todos/bulk`.
- Create request DTO:
  - `List<Long> completeIds` (optional)
  - `List<Long> deleteIds` (optional)
- Create response DTO:
  - `int completedCount`, `int deletedCount`
  - `List<Long> notFoundCompleteIds`, `List<Long> notFoundDeleteIds`
- Service implementation concept:
  - For completion: fetch existing todos by IDs (`findAllById`), compute missing IDs, set `completed=true`, saveAll.
  - For deletion: compute existing IDs similarly and call `deleteAllById` for those found.
  - Avoid double-processing if the same ID appears in both lists; apply deterministic ordering (decision: delete wins after complete, or vice versa) — see Unknowns.

**Impacted Areas**

- `TodoController.java`
- `TodoService.java`
- `TodoRepository.java` (likely no changes; JPA provides bulk methods)
- New DTOs under `src/main/java/com/sriram/my/todo/app/dto/`

**Data model / API changes (conceptual only)**

- New endpoint only.

**UI/UX impacts**

- None evidenced.

**Integration points / external dependencies**

- None.

**Security / privacy / compliance**

- Ensure request payload size is bounded (can be enforced later); protect against extremely large lists.
- Bulk delete is destructive; consider audit logging later (not evidenced).

**Testing plan**

- Integration tests with seeded data:
  - Complete multiple IDs with some missing.
  - Delete multiple IDs with some missing.
  - Both complete + delete in same request.
  - Duplicate IDs handling.

**Rollout strategy**

- Add endpoint behind optional feature flag `features.todos.bulk.enabled` default false until validated (conservative).
- Keep single-item endpoints as-is.

**Effort estimate:** 5 SP

**Definition of Done**

- [ ] Bulk endpoint implemented with explicit summary.
- [ ] Partial failures represented in response, not via errors.
- [ ] Tests cover not-found behavior and mixed operations.

---

### KAN-60 — Stats endpoint

**Objective**

Provide aggregated completion metrics without requiring clients to fetch all todos.

**Proposed Approach**

- Add `GET /api/todos/stats`.
- Create response DTO with fields `total`, `completed`, `active`.
- Repository:
  - Add count methods: `long count()` and `long countByCompletedTrue()` (derived query), then compute active.
- Optional overdue count (depends on KAN-58 dueDate):
  - If implemented, add `overdue` count as `dueDate < today AND completed=false`.
  - Guard overdue output behind feature flag or only include when dueDate feature is enabled.

**Impacted Areas**

- `TodoController.java`
- `TodoService.java`
- `TodoRepository.java`
- New DTO: `src/main/java/com/sriram/my/todo/app/dto/TodoStatsResponse.java`

**Data model / API changes (conceptual only)**

- New endpoint: `GET /api/todos/stats`.

**UI/UX impacts**

- None evidenced.

**Integration points**

- System clock if overdue is computed; consider injectable clock for testability (future-safe).

**Security / privacy / compliance**

- Read-only aggregation.

**Testing plan**

- Repository test for `countByCompletedTrue`.
- Controller integration test: stats reflect actual DB state after creating/completing/deleting.
- If overdue: tests with fixed clock and sample due dates.

**Rollout strategy**

- Endpoint can be enabled by default (low risk).
- If overdue is included, gate it behind `features.todos.dueDate.enabled`.

**Effort estimate:** 2 SP (without overdue) / 3 SP (with overdue)

**Definition of Done**

- [ ] Stats endpoint returns correct counts.
- [ ] Read-only behavior verified.
- [ ] Tests added.

## 6. Milestones & Sequencing

### Milestone 1 — Querying + Editing fundamentals

1. **KAN-56** (filters/search/sort) — enables better list UX; minimal model impact.
2. **KAN-57** (PATCH update) — foundational editing and completion toggle.

**Rationale:** Both are additive and don’t require schema changes, reducing early risk.

### Milestone 2 — Domain enrichment

3. **KAN-58** (dueDate + priority) — schema/domain changes; introduces new capabilities.

**Rationale:** Build on stable core; unlocks future features like overdue stats.

### Milestone 3 — Power features + reporting

4. **KAN-59** (bulk ops) — higher operational risk; best behind a feature flag.
5. **KAN-60** (stats) — low risk; optionally enhanced once dueDate exists.

**Dependencies**

- Overdue stats portion of KAN-60 depends on KAN-58.

## 7. Risks & Mitigations

- **Risk: Response schema change when adding dueDate/priority** (new JSON fields) may break strict clients.
  - *Mitigation:* Keep fields nullable; optionally feature-flag serialization; communicate change in release notes.
- **Risk: Inconsistent error handling** (current `RuntimeException` may surface as 500).
  - *Mitigation:* Add tests to lock existing behavior; consider later adding `@ControllerAdvice` as a separate story.
- **Risk: Bulk endpoint can be abused with huge payloads**.
  - *Mitigation:* Add request size limits and server-side validation later; document recommended max list sizes.
- **Risk: Ordering changes on list endpoint**.
  - *Mitigation:* Do not change default path; only sort when params provided.
- **Risk: Package mismatch in tests** (`com.example.demo` test imports `com.sriram.my.ToDoApplication`).
  - *Mitigation:* When implementing stories, align/repair test packages as part of story work (not in this plan-only PR); ensure CI passes.

## 8. QA / Validation Strategy

- **Local dev validation**
  - Run `./mvnw test`.
  - Run app and validate endpoints with curl/Postman.
- **Test data needs (conceptual)**
  - Seed a few todos with varying titles and completion states.
  - For due date: seed past and future dates.
  - For priority: each enum value.
- **Smoke checks**
  - Existing endpoints still function: create → list → complete → delete.
  - New endpoints function independently.

## 9. Release / Deployment Notes

- Build: Maven (`mvn clean package`), containerized via `Dockerfile`.
- No CI workflow evidenced in repo; assume manual or external CI.
- Observability: none evidenced (no logging config). Consider adding structured logs around bulk ops/stats later.
- DB: In-memory H2 means schema changes are applied at startup; if moved to persistent DB later, introduce migrations.

## 10. Open Decisions

- Whether to introduce `JpaSpecificationExecutor` vs derived queries for KAN-56.
- Exact error semantics for not-found cases across new endpoints (align with existing 500 behavior vs introduce 404 for new endpoints).
- Whether new Todo fields should always be serialized or gated (client compatibility).
- Bulk semantics when an ID appears in both `completeIds` and `deleteIds` (choose deterministic precedence).
- Whether overdue stats should be included in KAN-60 response immediately or only after KAN-58 is deployed.
