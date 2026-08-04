# Implementation Plan for Jira Stories

Date: 2026-08-04

## 1. Title + Date
**Codemie Capstone Project — Jira Implementation Plan**  
**Date:** 2026-08-04

## 2. Executive Summary
- Repository is a small Spring Boot 3.4.1 (Java 17) REST API for a simple Todo domain.
- Current functionality: list todos, create todo, delete todo, and mark todo as completed.
- Persistence uses Spring Data JPA with in-memory H2 configured in `application.properties`.
- No explicit authN/authZ, validation, error-handling, or API documentation is present.
- Test coverage is minimal (context load test only) and package structure appears inconsistent in tests.
- Jira stories were not provided via `{{jira_stories}}`; this plan focuses on **foundational, low-risk** improvements aligned with existing architecture.
- Plan proposes incremental milestones: baseline hardening → API quality → operability/deployment.
- All proposed work is designed to be backwards-compatible and reversible (feature flags/config where applicable).

## 3. Current State Summary

### Repo structure
- `pom.xml` — Maven build configuration
- `Dockerfile` — Container build for the Spring Boot app
- `src/main/java/com/sriram/my/ToDoApplication.java` — Spring Boot entrypoint
- `src/main/java/com/sriram/my/todo/app/...` — Todo domain packages
  - `controller/TodoController.java`
  - `model/Todo.java`
  - `repository/TodoRepository.java`
  - `service/TodoService.java`
- `src/main/resources/application.properties` — H2 + JPA configuration
- `src/test/java/com/example/demo/ToDoApplicationTests.java` — contextLoads test

### Runtime/stack, frameworks, tooling (as evidenced)
- **Java 17** (`pom.xml` property)
- **Spring Boot 3.4.1** (`pom.xml` parent)
- **Spring Web** (`spring-boot-starter-web`)
- **Spring Data JPA** (`spring-boot-starter-data-jpa`)
- **H2 in-memory DB** (`com.h2database:h2`, `application.properties` has `jdbc:h2:mem:testdb`)
- **Testing**: `spring-boot-starter-test` (JUnit 5)
- **Docker**: `Dockerfile` present (details not analyzed beyond presence)

### Key domains/modules
- **Todo** domain:
  - Entity: `Todo` with fields `id`, `title`, `completed`.
  - Service layer: `TodoService` provides CRUD-ish methods.
  - REST controller: `TodoController` exposes endpoints under `/api/todos`.

### Existing APIs/data flows (if present)
- `GET /api/todos` → `TodoController#getAllTodos()` → `TodoService#getAllTodos()` → `TodoRepository#findAll()`
- `POST /api/todos` → `TodoController#createTodo()` → `TodoService#saveTodo()` → `TodoRepository#save()`
- `DELETE /api/todos/{id}` → `TodoController#deleteTodo()` → `TodoService#deleteTodo()` → `TodoRepository#deleteById()`
- `PUT /api/todos/{id}/completed` → `TodoController#updateTodo()` → `TodoService#updateTodo()` → sets completed `true` and saves

### Deployment approach (if present)
- Docker-based containerization via `Dockerfile`.
- No CI workflow files discovered at repository root.

## 4. Jira Story Breakdown

> **Note:** The required context variable `{{jira_stories}}` was not present in this run, and no Jira story list exists in the repository.  
> To remain compliant with “NO assumptions”, the below are **placeholder plan items** that should be mapped to real Jira story IDs/titles once provided.

### STORY-PLACEHOLDER-1 — API error handling + validation baseline
- **Description:** Introduce consistent request validation and structured error responses.
- **Acceptance Criteria (proposed):**
  - Invalid payloads return 400 with a stable JSON shape (timestamp, status, error, message, path).
  - Not-found returns 404 instead of generic 500.
  - Existing successful responses remain unchanged.
- **Mapping to repo:**
  - Controller: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Model: `src/main/java/com/sriram/my/todo/app/model/Todo.java`

### STORY-PLACEHOLDER-2 — Add update endpoint for Todo title
- **Description:** Allow updating a todo’s title without changing completion status.
- **Acceptance Criteria (proposed):**
  - `PUT /api/todos/{id}` updates title.
  - Returns 404 if id not found.
  - Rejects blank title.
- **Mapping to repo:** same as above.

### STORY-PLACEHOLDER-3 — Improve test coverage and fix test package mismatch
- **Description:** Add unit/integration tests for controller/service, and align test package structure.
- **Acceptance Criteria (proposed):**
  - Tests cover CRUD + completed toggle + validation errors.
  - Build passes with `mvn test`.
- **Mapping to repo:**
  - Tests: `src/test/java/...`

## 5. Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| Actual Jira stories (IDs, titles, AC) | No `{{jira_stories}}` provided; repo root has no story docs | Plan may not match required scope | Provide placeholder story breakdown aligned with current app + common hardening | Obtain Jira story list and replace placeholders 1:1 |
| Expected API response shapes (DTOs vs entity) | `TodoController` returns `Todo` entity directly | Changing shapes could break clients | Keep responses as-is; introduce DTOs only if mandated | Contract tests / stakeholder review |
| Auth requirements | No Spring Security dependency in `pom.xml` | Security gaps if required | Do not add auth in plan unless specified; only note as risk | Confirm security requirements |
| Database persistence target (in-memory vs external) | `application.properties` uses H2 mem | Production readiness concerns | Keep H2 for dev; plan mentions external DB as optional | Deployment review |
| Completed semantics (toggle vs set true) | `updateTodo` sets `completed=true` only | UX mismatch if expecting toggle | Keep behavior; mention option to toggle as open decision | Product confirmation |

## 6. Implementation Plan (Story-by-Story)

### STORY-PLACEHOLDER-1 — API error handling + validation baseline
- **Objective:** Improve API robustness without breaking existing successful flows.
- **Proposed Approach:**
  - Add Bean Validation annotations to `Todo` (or request DTO if later required) for `title`.
  - Add a global exception handler (`@ControllerAdvice`) to translate:
    - validation failures → 400
    - not found (custom exception in service) → 404
    - fallback → 500
- **Impacted Areas:**
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - `src/main/java/com/sriram/my/todo/app/model/Todo.java`
  - (new) `.../controller/advice/*` (path TBD)
- **Data model / API changes (conceptual only):**
  - No DB schema change; add request validation rules.
- **UI/UX impacts:** N/A (no UI in repo).
- **Integration points / external dependencies:** none.
- **Security / privacy / compliance considerations:**
  - Avoid leaking stack traces in API responses.
- **Testing plan:**
  - Unit tests for exception handler mapping.
  - MVC tests for 400/404 scenarios.
- **Rollout strategy:**
  - Backwards-compatible; only changes error responses (documented).
- **Effort estimate:** **M (3 pts)**.
- **Definition of Done checklist:**
  - [ ] Validation rules documented
  - [ ] 400/404/500 responses verified
  - [ ] Tests added and passing

### STORY-PLACEHOLDER-2 — Add update endpoint for Todo title
- **Objective:** Support editing existing todos.
- **Proposed Approach:**
  - Add a new controller method `PUT /api/todos/{id}`.
  - Add service method to fetch, update title, save.
  - Reuse not-found exception from Story 1.
- **Impacted Areas:**
  - `TodoController.java`, `TodoService.java`, potentially `TodoRepository.java` (likely not needed).
- **Data model / API changes (conceptual only):**
  - No schema changes.
- **UI/UX impacts:** N/A.
- **Integration points / external dependencies:** none.
- **Security / privacy / compliance considerations:** none beyond standard validation.
- **Testing plan:**
  - MVC tests for update success and 404.
  - Validation test for blank title.
- **Rollout strategy:**
  - Additive endpoint, no breaking changes.
- **Effort estimate:** **S (2 pts)**.
- **Definition of Done checklist:**
  - [ ] Endpoint documented
  - [ ] Tests cover positive/negative cases

### STORY-PLACEHOLDER-3 — Improve test coverage and fix test package mismatch
- **Objective:** Increase confidence and enable safe iteration.
- **Proposed Approach:**
  - Align test package naming with main application package (`com.sriram.my`).
  - Add integration tests using `@SpringBootTest` + `TestRestTemplate` or `MockMvc`.
  - Add service unit tests with mocked repository.
- **Impacted Areas:**
  - `src/test/java/...` (current test: `src/test/java/com/example/demo/ToDoApplicationTests.java`).
- **Data model / API changes:** none.
- **UI/UX impacts:** none.
- **Integration points:** none.
- **Security / privacy:** ensure no secrets hardcoded in tests.
- **Testing plan:**
  - CRUD flow tests
  - Completed update tests
  - Validation and not-found tests
- **Rollout strategy:**
  - Tests only; no runtime behavior changes.
- **Effort estimate:** **M (3 pts)**.
- **Definition of Done checklist:**
  - [ ] `mvn test` green
  - [ ] Coverage includes controller/service core paths

### Sizing method
- **S (2 pts):** small, localized changes with straightforward tests
- **M (3 pts):** multi-file changes or new cross-cutting concern (e.g., error handling)
- **L (5 pts):** requires design decisions, migrations, or major API changes

## 7. Milestones & Sequencing
1. **Milestone 1 — Baseline Hardening**
   - STORY-PLACEHOLDER-1 (enables safer API evolution)
2. **Milestone 2 — Functional Expansion**
   - STORY-PLACEHOLDER-2 (depends on not-found/error handling conventions)
3. **Milestone 3 — Quality Gate**
   - STORY-PLACEHOLDER-3 (parallelizable, but best after endpoint conventions are set)

## 8. Risks & Mitigations
- **Risk:** Plan diverges from actual Jira scope.
  - **Mitigation:** Replace placeholders immediately once Jira stories are provided; keep plan structure.
- **Risk:** Error response shape change may break unknown clients.
  - **Mitigation:** Keep success responses unchanged; document error schema; consider compatibility header/versioning if needed.
- **Risk:** In-memory H2 not suitable for production.
  - **Mitigation:** Treat as dev default; externalize DB config via env vars when productionizing.

## 9. QA / Validation Strategy
- Local verification:
  - `./mvnw test`
  - `./mvnw spring-boot:run` and manual API smoke with curl/Postman
- Test data:
  - Use H2 in-memory and seed via API calls.
- Smoke checks:
  - Create → list → update title → mark completed → delete

## 10. Release / Deployment Notes
- Docker build should continue to work (no code changes planned in this PR).
- Add basic runtime monitoring later if actuator is introduced (not currently in dependencies).
- No CI pipeline is present; consider adding GitHub Actions later (out of scope for this plan artifact).

## 11. Open Decisions
- Confirm actual Jira story list (`{{jira_stories}}`) and replace placeholders with real IDs/AC.
- Decide whether completion should be **toggle** or **set-to-true** only.
- Decide whether controller should return entities or DTOs for long-term API stability.
