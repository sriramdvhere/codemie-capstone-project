# Implementation Plan for Jira Stories (KAN-91)
**Date:** 2026-08-05

## Executive Summary

- This repo is a small Spring Boot 3.4.1 ToDo REST API using Spring Web + Spring Data JPA and an in-memory H2 database.
- Existing functionality covers: list todos, create todos, delete todos, and mark todos as completed.
- KAN-91 is a process/delivery story: it asks for the (external) input text of enhancement requests to be provided so that these can be turned into discrete Jira stories.
- There are currently no enhancement requests in the Jira issue description (it explicitly says input was "-"), so this plan focuses on how to collect, validate, and translate those requests with minimal risk and maximum reversibility.
- Plan proposes a low-scope, backwards-compatible path: define an intake template for enhancement stories, validate against the current app architecture, and then create multiple discrete Jira stories in KAN.
- Identifies key unknowns (requirements input missing) and documents conservative decisions to keep future options open.
- Provides a testing/QA/release strategy that would apply to future derived enhancements, aligned to the existing spring-boot + JUnit setup.

## Current State Summary

### Repo structure

- `mvnw`, `mvnw.cmd`: Maven wrappers
- `pom.xml`: Spring Boot Maven build
- `Dockerfile`, `.dockerignore`: containerization artifacts
- `src/main/java/com/sriram/my/todo/app/`: app code
  - `controller/TodoController.java`: REST endpoints
  - `model/Todo.java`: JPA entity
  - `repository/TodoRepository.java`: Spring Data repository
  - `service/TodoService.java`: business logic
- `src/main/resources/application.properties`: H2 config (in-memory db)
- `src/test/java/com/example/demo/ToDoApplicationTests.java`: smoke test bootstrap (note: package mismatch vs main code)

### Runtime/stack, frameworks, tooling (evidenced)

- Java 17 (`pom.xml`: `<java.version>17</java.version>`)
- Spring Boot 3.4.1 (`pom.xml` parent)
- Spring Web for REST controllers
- Spring Data JPA + Hibernate for persistence
- H2 (in-memory) DB for runtime
- Testing: `spring-boot-starter-test` (JUnit 5 via Spring Boot)

- Build/run: `./mvnw spring-boot:run` or `mvn test` (implied by maven structure)
- Container: `Dockerfile` present but not analyzed in detail in this plan (beyond scope)

### Key domains/modules

- ToDo domain (`Todo` entity): id, title, completed
- Rest layer: `TodoController` under `/api/todos`
- Service layer: `TodoService` with basic CRUD + mark-completed
- Repository: `TodoRepository` (Spring Data conventions)

### Existing APIs/data flows (evidenced)

Controller (`src/main/java/com/sriram/my/todo/app/controller/TodoController.java`):

- GET `/api/todos` -> list all todos (`List<Todo>`)
- POST `/api/todos` -> create todo (request body: `Todo`)
- DELETE `/api/todos/{id}` -> delete todo by id
- PUT `/api/todos/{id}/completed` -> mark todo completed (service sets `completed=true`)

### Deployment approach (if present)

- Dockerfile exists (no Kubernetes/Heroku/Terraform in repo tree).
- No CI/CD config files observed in repo tree (e.g., GitHub Actions). This is tracked as an Unknown below.

## Jira Story Breakdown

> Input Jira stories: only KAN-91 was provided in context.

### KAN-91 — Provide enhancement stories input for Jira creation

**ID:** KAN-91

**Title:** Provide enhancement stories input for Jira creation  
**Description (as in Jira):**  
As an agile delivery agent, I want the enhancement request details ({{enhancement_stories}}) provided, so that I can create accurate Jira user stories in project KAN.  
**Acceptance Criteria (as in Jira):**  
- Given the user has enhancement requests to implement, when they provide the enhancement stories text, then the delivery agent can parse them into discrete items for Jira creation.  
- Given enhancement stories are provided, when Jira stories are created, then each includes a summary, structured description, and clear testable acceptance criteria.

**Mapping to repo modules/components:**  
- This story is primarily a process input story; it does not map to an in-repo feature directly.  
- However, the enhancement stories that will be produced later are expected to map to the existing ToDo stack:
  - REST API layer: `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - Service layer: `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - Persistence: `src/main/java/com/sriram/my/todo/app/model/Todo.java`, `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
  - Configuration: `src/main/resources/application.properties`

## Unknowns & Decisions (No-Assumption Compliance)

| Unknown / Missing Detail | Evidence searched (files/paths) | Impact if wrong | Conservative decision taken (reversible) | Validation step to confirm later |
|---|---|---|---|---|
| The actual enhancement requests text (`{{enhancement_stories}}`) is missing. | Jira issue KAN-91 description explicitly says input was “-”. | Cannot produce a story-by-story implementation plan for enhancements; risk of inventing requirements. | Limit this plan to (a) documenting current state and (b) defining a safe intake/templating process to collect enhancement requests before creating additional Jira stories. | Stakeholder review: provide enhancement request backlog; then update plan / create new Jira stories from that text. |
| Target UX/UI surface is unknown (API-only vs UI exists elsewhere). | Repo tree shows only backend Java app; no frontend folder. | UI requirements could be mis-scoped. | Treat repo as backend-only REST API until evidence of UI appears. | Confirm via product/demo; search for UI repo(s) or API consumers. |
| AuthN/AuthZ requirements unknown (public API vs secured). | `pom.xml` has no Spring Security dependency; controller has no auth annotations. | Security omissions could be critical if exposed publicly. | Assume current API is unauthenticated; any enhancement story requiring auth should be a separate, explicit story with clear AC and minimal default-deny rollout (feature flag). | Stakeholder confirmation + threat model; verify deployment exposure. |
| Persistence/migrations approach unknown (schema evolution). | No Flyway/Liquibase deps in `pom.xml`; H2 in-memory configured in `application.properties`. | Enhancement stories needing schema changes may be risky without migrations. | Prefer additive, optional columns/fields and keep endpoints backwards compatible; propose introducing migrations only as a separate story when required. | Review production DB choice; decide migration tool if/when persistent DB used. |
| CI/CD pipeline and environments unknown. | Repo tree shows no `.github/workflows/*`. | Testing/release steps may be incomplete. | Keep rollout plan environment-agnostic; recommend adding CI/CD later as separate story (not in scope). | Confirm with repo settings; inspect deployment docs if any exist. |

## Implementation Plan (Story-by-Story)

### KAN-91 — Provide enhancement stories input for Jira creation

**Objective**
- Collect actionable enhancement request details in a consistent format so they can be translated into discrete Jira stories that align with this repo’s architecture.

**Proposed Approach**
1. Define an enhancement intake template that forces the minimum viable detail per request:
   - Problem statement / user value
   - Current behavior (if changing something that exists)
   - Desired behavior
   - API changes desired (endpoints/fields), if any
   - Data model impacts (new fields/entities), if any
   - Non-functional requirements (performance, security, auditing)
   - Acceptance criteria (Given/When/Then), testable
2. Validate each enhancement request against repo evidence:
   - Does it touch `TodoController` API surface?
   - Does it require service logic changes in `TodoService`?
   - Does it require entity changes in `Todo` or repository changes?
3. Split enhancements into separate Jira stories with:
   - One primary outcome each
   - Clear AC and test plan notes
   - Backwards-compatible rollout notes (flags/config) when relevant

**Impacted Areas**
- Jira/process only for KAN-91.
- Downstream enhancement stories will likely impact:
  - `src/main/java/com/sriram/my/todo/app/controller/TodoController.java`
  - `src/main/java/com/sriram/my/todo/app/service/TodoService.java`
  - `src/main/java/com/sriram/my/todo/app/model/Todo.java`
  - `src/main/java/com/sriram/my/todo/app/repository/TodoRepository.java`
  - `src/main/resources/application.properties`

**Data model / API changes (conceptual only)**
- None for KAN-91 itself.
- For future enhancement stories: only propose additive changes by default (new optional fields/endpoints) unless an enhancement explicitly requires breaking behavior.

**UI/UX impacts**
- Unknown (no UI present in repo). Treat as API-only unless new evidence appears.

**Integration points / external dependencies**
- None evidenced beyond H2 (runtime) and Spring Boot starter deps.

**Security / privacy / compliance considerations**
- Ensure enhancement requests explicitly call out:
  - Whether endpoints are public or require authentication
  - Whether PII is introduced (currently none evidenced)
  - Whether audit/logging is required

**Testing plan**
- For KAN-91 itself: N/A (process story).
- For derived enhancement stories (standardized expectations):
  - Unit tests for service-layer logic (JUnit)
  - Controller integration tests (Spring Boot test + MockMvc) for new/changed endpoints
  - Persistence tests if query methods added
  - Regression tests for existing endpoints: GET/POST/DELETE/PUT completed

**Rollout strategy**
- KAN-91: produce enhancement backlog text + review; then create Jira stories.
- For derived stories: prefer feature flags/config toggles if behavior changes are user-visible or risky.

**Effort estimate**
- T-shirt sizes:
  - XS: documentation / small config change
  - S: small endpoint or small logic change
  - M: multi-layer change (controller+service+db)
  - L: cross-cutting concerns (security, migrations, multi-entity)
  - XL: architectural change
- KAN-91 estimate: XS (gathering + formatting + review).

**Definition of Done checklist**
- [ ] Enhancement requests text is provided in the agreed template format
- [ ] Each enhancement item is discrete and independently deliverable
- [ ] Each item includes testable acceptance criteria
- [ ] Each item includes a mapping note to likely repo modules (controller/service/model)
- [ ] Stakeholder review completed; items ready for Jira story creation in KAN

## Milestones & Sequencing

**Milestone 0 — Intake & Backlog Formation**
- KAN-91: Collect enhancement request details and normalize into discrete items.

**Milestone 1+ — Implementation Milestones (pending enhancement input)**
- After enhancement input is provided, group derived stories by dependency order:
  1. Data model / persistence foundations (if any)
  2. Service logic changes
  3. Controller/API changes
  4. Hardening: validation, error handling, security
  5. Observability & deployment improvements (if requested)

## Risks & Mitigations

- Risk: Missing enhancement input leads to invented requirements.  
  Mitigation: This plan explicitly avoids defining enhancements; it defines an intake process only.
- Risk: Enhancements require schema evolution but repo uses in-memory H2 without migrations.  
  Mitigation: Keep changes additive; introduce Flyway/Liquibase only via explicit, separate story.
- Risk: Security requirements appear late (authz/authn).  
  Mitigation: Treat security as separate, early foundational story once requirements are known; use staged rollout.
- Risk: Test package mismatch reduces test effectiveness.  
  Mitigation: For future work, add/adjust tests in correct package as part of enhancement stories (not in scope here).

## QA / Validation Strategy

- Maintain a minimal smoke checklist for existing endpoints:
  - Create todo, list todos, mark completed, delete
- For each future enhancement story:
  - Define expected request/response examples
  - Validate via integration tests and local run (`./mvnw test`, `./mvnw spring-boot:run`)
- Test data needs:
  - Use H2 in-memory for dev/test; seed via API calls in tests

## Release / Deployment Notes

- No CI/CD configuration is present in repo tree; release steps appear to be manual or external.
- Dockerfile exists; container build/run should be validated during delivery of future enhancement stories.
- Observability/monitoring not evidenced; if required, create explicit stories for logging/metrics.

## Open Decisions

- What are the actual enhancement requests (`{{enhancement_stories}}`)?
- Is there any UI/client to consider, or is this service API-only?
- Will a persistent DB be used (vs in-memory H2), and do we need migrations?
- Do we need authentication/authorization and role-based access?
- What environments exist (dev/stage/prod) and what is the deployment pipeline?
