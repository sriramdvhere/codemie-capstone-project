# Implementation Plan for Jira Stories (KAN-99, KAN-100)

**Date:** 2026-08-06

## Executive Summary

- Deliver two additive, backwards-compatible API enhancements to the existing Todo Spring Boot service.
- KAN-99 extends `GET /api/todos` with optional query params for completion filtering (`completed`) and title search (`q`).
- KAN-100 adds an optional `dueDate` to the `Todo` entity and two new endpoints: set/clear due date and list overdue todos.
- Follow existing layered architecture (Controller → Service → Repository → JPA/H2).
- Keep default behavior unchanged when new parameters/endpoints are not used.
- Introduce minimal repository query methods (Spring Data derived queries) to avoid large refactors.
- Add focused tests at repository/service/controller levels to prevent regressions.
- Provide safe rollout via feature flags/config toggles only if needed; otherwise rely on additive contracts.
- Document unknowns explicitly (e.g., date format, timezone definition of “today”, error payload conventions).

## Current State Summary

### Repo structure

Evidence from repository tree (`/` and `/src`):

- Root: `pom.xml`, `Dockerfile`, `README.md`, Maven wrapper (`mvnw`, `mvnw.cmd`)
- Main code: `src/main/java/com/sriram/my/todo/app/`
  - `controller/TodoController.java`
  - `service/TodoService.java`
  - `repository/TodoRepository.java`
  - `model/Todo.java`
- Config: `src/main/resources/application.properties`
- Tests: `src/test/java/com/example/demo/ToDoApplicationTests.java`

### Runtime/stack, frameworks, tooling (as evidenced)

- Java 17 (`pom.xml` property `java.version=17`)
- Spring Boot 3.4.1 (`spring-boot-starter-parent`)
- Spring Web + Spring Data JPA (`pom.xml` dependencies)
- H2 in-memory database (`pom.xml` and `application.properties`)
- Build tooling: Maven + Spring Boot Maven plugin (`pom.xml`)
- Containerization: `Dockerfile` exists; `README.md` describes `docker build`/`docker run`.

### Key domains/modules

- **Todo domain**: JPA entity `Todo` with fields `id`, `title`, `completed`.
  - `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- **REST API**: CRUD-ish endpoints for Todo.
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- **Business logic**: thin service wrapper.
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- **Persistence**: `TodoRepository` extends `JpaRepository<Todo, Long>`.
  - `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

### Existing APIs/data flows (if present)

From `TodoController.java` and `README.md`:

- `GET /api/todos` → `TodoService.getAllTodos()` → `TodoRepository.findAll()`
- `POST /api/todos` → `TodoService.saveTodo(todo)` → `TodoRepository.save(todo)`
- `DELETE /api/todos/{id}` → `TodoService.deleteTodo(id)` → `TodoRepository.deleteById(id)`
- `PUT /api/todos/{id}/completed` → `TodoService.updateTodo(id)`
  - loads by id, sets `completed=true`, saves.

### Deployment approach (if present)

- Local run: `./mvnw spring-boot:run` (`README.md`)
- Jar build/run: `./mvnw clean package` then `java -jar ...` (`README.md`)
- Docker: `docker build` + `docker run -p 8080:8080 ...` (`README.md`, `Dockerfile`)

## Jira Story Breakdown

> Source: Jira story text provided in chat (KAN-99, KAN-100).

### KAN-99 — Add advanced todo retrieval API (filter by completion + search by title)

- **Description (as provided):**
  - Add optional query params to `GET /api/todos`:
    - `completed=true|false` filters by completion status
    - `q=<text>` searches todos whose `title` contains text (case-insensitive)
    - Can be combined
    - No params → existing behavior (return all)
  - Out of scope: auth changes, endpoint path changes, default behavior changes.
- **Acceptance Criteria (as provided):**
  - `GET /api/todos?completed=true` returns only completed todos.
  - `GET /api/todos?completed=false` returns only incomplete todos.
  - `GET /api/todos?q=<text>` returns case-insensitive title matches.
  - `GET /api/todos?completed=false&q=<text>` applies both.
  - No query params returns same response as before.
  - Other endpoints remain unchanged.

**Mapping to existing modules/components (with file paths):**

- Controller enhancement:
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- Service enhancement:
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- Repository enhancement (derived query methods / optional specs):
  - `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
- Entity field used for search/filter:
  - `src/main/java/com/sriram/my/todo/app/model/Todo.java` (`title`, `completed`)

### KAN-100 — Add due dates and overdue reporting endpoints for todos

- **Description (as provided):**
  - Add optional `dueDate` to Todo (e.g., `LocalDate`).
  - Add endpoints:
    - `PUT /api/todos/{id}/due-date` sets or clears due date (body has `dueDate` or null)
    - `GET /api/todos/overdue` lists todos where `completed=false` and `dueDate` is before “today”
  - Out of scope: changing create payload requirements, changing completion endpoint semantics, timezone-specific scheduling beyond server “today”.
- **Acceptance Criteria (as provided):**
  - Optional `dueDate` stored without breaking existing create/list responses.
  - PUT endpoint sets date; PUT with null clears.
  - Overdue endpoint returns only incomplete todos with dueDate before current server date.
  - Existing endpoints unchanged.

**Mapping to existing modules/components (with file paths):**

- Entity extension:
  - `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- New controller routes:
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- New service methods:
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- New repository query:
  - `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

## Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Exact API response/error conventions (status codes, error body schema) | `TodoController.java`, `TodoService.java`, tests in `src/test/...` | Clients may receive inconsistent errors or unexpected status codes | Preserve current style (void methods, RuntimeException) for existing endpoints; for new endpoints, propose aligning with Spring defaults unless existing pattern is formalized | Review API contract with stakeholders; add controller tests asserting expected status codes |
| Date format for `dueDate` in JSON | No DTOs exist; only entity `Todo.java` | Incorrect serialization/deserialization may break clients | Use Spring Boot default Jackson `LocalDate` format (ISO-8601 `yyyy-MM-dd`) in conceptual design; keep endpoint additive | Confirm by running contract tests / sample requests in Postman; document format in README later (out of this plan scope) |
| Definition of “today” / timezone | No timezone config in `application.properties` | Overdue results may differ by timezone | Use server-local date via `LocalDate.now()` (as story suggests “server’s current date”), keep logic encapsulated in service for later adjustment | Validate with product owner; add a unit test using Clock abstraction if introduced later |
| Whether `GET /api/todos` should support empty `q` behavior | No guidance in story | Could return all or none, leading to surprises | Treat missing/blank `q` as “not provided” (no search filter) to remain backwards-compatible | Add tests for `q=` and whitespace cases; confirm expected behavior with stakeholders |
| Case-insensitive search behavior on H2 vs other DBs | DB is H2 in-memory now | Future DB migration could change semantics/perf | Prefer repository methods using `ContainingIgnoreCase` (Spring Data) to keep intent explicit | Integration test with H2 now; if DB changes, add DB-specific tests |
| Schema migration approach for adding `dueDate` column | No Flyway/Liquibase in repo | Adding field may rely on Hibernate DDL auto behavior | Since DB is in-memory H2, rely on JPA schema generation by default; keep plan conceptual and avoid introducing migration tooling unless needed | Confirm current `spring.jpa.hibernate.ddl-auto` behavior (not set); run app to verify table creation |
| Whether API should support partial updates via DTOs vs entity binding | Controller currently binds entity directly (`@RequestBody Todo`) | Introducing DTOs could be a bigger change | Keep additive endpoints minimal; for due-date endpoint, use a small request payload DTO conceptually, but defer if team prefers entity binding | Code review decision; create minimal DTO only if needed |

## Implementation Plan (Story-by-Story)

### Sizing Method

- **T-shirt sizes** used for effort estimates:
  - **XS**: ≤ 0.5 day
  - **S**: ~1 day
  - **M**: 2–3 days
  - **L**: 4–6 days

### KAN-99 Implementation Plan

#### Objective

Add optional filtering and search capabilities to `GET /api/todos` without changing default behavior.

#### Proposed Approach

- Extend `TodoController.getAllTodos()` to accept optional query parameters:
  - `@RequestParam(required=false) Boolean completed`
  - `@RequestParam(required=false, name="q") String query`
- Add a new service method (or overload) that accepts these optional parameters and routes to appropriate repository queries.
- Implement repository-level derived query methods using Spring Data JPA naming to support:
  - Filter by completion
  - Search by title (contains, ignore case)
  - Combined filter + search
- Ensure if both params are absent (or `q` blank per decision), the service calls existing `findAll()`.

#### Impacted Areas (components/modules/services + file path hints)

- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

#### Data model / API changes (conceptual only)

- **API** (additive):
  - `GET /api/todos?completed={true|false}&q={text}`
- **No entity/schema change** needed.

#### UI/UX impacts

- None in repo (no frontend present). API consumers can optionally add query params.

#### Integration points / external dependencies

- Spring Data JPA query derivation.
- H2 database behavior for `LIKE` / case-insensitive matching via Spring abstraction.

#### Security / privacy / compliance considerations

- No auth in current repo; keep endpoint public as-is.
- Validate/limit input length for `q` conceptually to avoid pathological queries (decision can be deferred; minimal scope).

#### Testing plan

- **Repository tests** (if added): verify derived queries return expected subsets.
- **Service tests**: verify routing logic:
  - no params → findAll
  - only completed → completed filter query
  - only q → title contains ignore case query
  - both → combined query
- **Controller tests** (MockMvc):
  - Verify HTTP 200 and JSON payload matches expectations for each query param combination.
  - Verify backwards compatibility: `/api/todos` unchanged.

#### Rollout strategy

- Additive change; no breaking API.
- Optional: feature flag not required for query params, but if risk-averse, implement a config toggle that disables filtering/search and falls back to `findAll()`.

#### Effort estimate

- **S** (1 day): small controller/service changes + repository methods + tests.

#### Definition of Done checklist

- [ ] `GET /api/todos` supports `completed` and `q` as optional query params.
- [ ] Combining params applies AND logic.
- [ ] No-param behavior remains unchanged.
- [ ] Existing endpoints unchanged.
- [ ] Automated tests cover the new query behaviors.
- [ ] Basic documentation notes prepared (in code comments or future README update—out of scope for this PR).

### KAN-100 Implementation Plan

#### Objective

Introduce optional due dates for todos and provide overdue reporting via new endpoints.

#### Proposed Approach

- Extend `Todo` entity with an optional `dueDate` field (conceptually `java.time.LocalDate`).
- Add new controller endpoints:
  - `PUT /api/todos/{id}/due-date`
    - Request body: a small JSON payload with `dueDate` that can be `null`.
  - `GET /api/todos/overdue`
    - Returns list of overdue todos.
- Implement service methods:
  - `setDueDate(id, dueDate)` with null meaning clear.
  - `getOverdueTodos(today)` using server-local date.
- Implement repository query:
  - Find where `completed=false` and `dueDate < today`.

#### Impacted Areas (components/modules/services + file path hints)

- `src/main/java/com/sriram/my/todo/app/model/Todo.java`
- `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
- `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
- `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`

#### Data model / API changes (conceptual only)

- **Entity**: add nullable `dueDate` column.
  - Option: `LocalDate dueDate;` (preferred) vs `LocalDateTime`.
  - Decision: use `LocalDate` per story example.
- **API** (new endpoints):
  - `PUT /api/todos/{id}/due-date` with payload like:
    - `{ "dueDate": "2026-08-31" }` or `{ "dueDate": null }`
  - `GET /api/todos/overdue`

#### UI/UX impacts

- None in repo (no frontend present).

#### Integration points / external dependencies

- JPA schema generation for new field.
- Jackson JSON serialization of `LocalDate`.

#### Security / privacy / compliance considerations

- No PII introduced.
- Validate dueDate input (must parse; ensure reasonable bounds if required—unknown, keep minimal).
- Avoid leaking stack traces in errors (currently `RuntimeException` may bubble; align with current patterns until standardized).

#### Testing plan

- **Entity/repository**:
  - Persist a todo with dueDate and ensure it is stored/retrieved.
  - Overdue query: create todos with dueDate before/after today and completed true/false; validate only overdue incomplete are returned.
- **Service**:
  - Set due date, clear due date.
  - Overdue calculation uses “today” consistently.
- **Controller (MockMvc)**:
  - PUT due-date sets/clears and returns success status.
  - GET overdue returns correct list.
  - Regression: other endpoints still operate.

#### Rollout strategy

- Additive change; existing JSON consumers should tolerate an extra nullable field in responses.
- If strict clients exist that fail on unknown fields (unlikely for JSON), consider versioning; unknown in this repo, so keep default additive plan.

#### Effort estimate

- **M** (2–3 days): entity change + new endpoints + repository method + tests; may include debugging JPA DDL behavior.

#### Definition of Done checklist

- [ ] `Todo` supports nullable `dueDate`.
- [ ] `PUT /api/todos/{id}/due-date` sets and clears due dates per AC.
- [ ] `GET /api/todos/overdue` returns only incomplete todos with dueDate before server today.
- [ ] Existing endpoints remain unchanged.
- [ ] Automated tests cover due date and overdue behavior.

## Milestones & Sequencing

1. **Milestone 1: Retrieval enhancements (KAN-99)**
   - Rationale: no schema changes; fastest value; low risk.
2. **Milestone 2: Due dates + overdue reporting (KAN-100)**
   - Rationale: introduces entity/schema change; depends on stable retrieval patterns and test scaffolding.

Dependencies:
- KAN-100 does not strictly depend on KAN-99, but doing KAN-99 first establishes patterns for query params and repository queries.

## Risks & Mitigations

- **Risk: ambiguous “today” timezone** → Mitigation: encapsulate date source in service; optionally introduce `Clock` later.
- **Risk: derived query naming incorrect / inefficient** → Mitigation: repository integration tests with H2.
- **Risk: schema generation differences** (H2 in-memory vs future persistent DB) → Mitigation: keep migrations as a future decision; add test coverage.
- **Risk: API contract drift** (status codes / error responses) → Mitigation: add controller tests that lock expected behavior; consider standard exception handling later (out of scope).

## QA / Validation Strategy

- Environments:
  - Local dev with H2 in-memory (current default).
  - Docker container run (per README) to confirm behavior matches.
- Test data needs:
  - Seed a small set of todos with varying titles, completion status, and due dates (before/after today).
- Smoke checks (manual):
  - `GET /api/todos` no params
  - `GET /api/todos?completed=false`
  - `GET /api/todos?q=buy`
  - `PUT /api/todos/{id}/due-date` set and clear
  - `GET /api/todos/overdue`

## Release / Deployment Notes

- No CI/CD configuration found in repo tree; release remains via Maven build and/or Docker as documented in `README.md`.
- Observability/monitoring not present (no Actuator dependency). If needed, consider adding later (out of scope).

## Open Decisions

- Confirm `dueDate` JSON format expectation (proposed ISO `yyyy-MM-dd`).
- Confirm behavior for blank `q` parameter.
- Confirm whether to standardize error handling and HTTP status codes for not-found scenarios (currently `RuntimeException`).
- Confirm whether to introduce a `Clock` abstraction for deterministic tests around “today”.
