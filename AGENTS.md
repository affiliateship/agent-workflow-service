AGENTS.md — Workflow Backend
Instructions for coding agents working in the backend repository. Apply these conventions to every task unless the user explicitly authorizes a change.
1. Working agreement
- Read this file, the README, relevant technical design, existing implementation, and tests before editing. Do not assume proposed design is already implemented.
- Implement the requested milestone only. Keep changes small, cohesive, and reviewable. Do not rewrite unrelated working code or add speculative infrastructure.
- Prefer the simplest solution that meets the acceptance criteria. Follow existing conventions before introducing a new pattern. Extract common code when it removes meaningful duplication, not in anticipation of hypothetical reuse.
- Preserve existing API contracts, data, migrations, and user changes. If a breaking change is necessary, describe its impact and coordinate the backend contract, frontend types, tests, and documentation in the same milestone.
- Do not invent requirements or silently make major architectural decisions. Ask about decisions that alter user-facing behavior, data integrity, security, or scope; document minor assumptions.
- Complete the smallest usable vertical slice before expanding to another stage.
- Inspect the diff and run the applicable validations. Never claim an unrun or failed test passed. Report changed behavior, files, commands/results, known limitations, and the next step.
- Never commit secrets, generated build directories, local configuration, or unrelated changes. Do not commit, push, deploy, delete persistent data, or perform destructive migrations unless explicitly requested.
2. Architecture and technology
Maintain a Java 21, Spring Boot, Maven, PostgreSQL, Flyway and Spring JDBC application. Use the existing versions in pom.xml. A single backend process and database are enough for the planning MVP.

The fixed workflow is REQUIREMENTS -> TECHNICAL_PLAN -> STORIES. Each stage has one primary agent and at most one optional specialist reviewer. Human approval is required before the next stage. No automatic chain of work.

3. Folder and package structure
The initial starter has a deliberately small flat package (Application, Api, PlanningService, Contracts, Stage, LlmGateway, Worker). As features grow, organize by domain. The following is the target, not a mandate to migrate all files immediately:
src/
  main/
    java/com/aiworkflow/
      Application.java
      project/
        ProjectController.java
        ProjectService.java
        ProjectRepository.java
        dto/                      # HTTP request/response contracts
      planning/
        PlanningController.java
        PlanningService.java
        ArtifactRepository.java
        Stage.java
        Contracts.java
        dto/
      agent/
        AgentController.java
        AgentService.java
        AgentRepository.java
        dto/
      execution/
        ExecutionController.java
        ExecutionService.java
        ExecutionRepository.java
        Worker.java
      llm/
        LlmGateway.java
        LlmClient.java            # Introduce when a second protocol needs it
        OpenAiCompatibleClient.java
        MockClient.java
      export/
        MarkdownExporter.java
      config/                     # Spring wiring, properties
      common/                     # Only genuinely shared errors/utilities
    resources/
      application.yml
      db/migration/
  test/
    java/com/aiworkflow/         # Mirror production packages
README.md
pom.xml
compose.yaml
AGENTS.md
- Keep controllers thin: HTTP mapping, request validation, response status. Do not execute SQL, construct prompts, or make business decisions inside controllers.
- Services own business rules and transaction boundaries. Repositories own SQL and persistence mapping when extracted. Provider clients own network and provider-specific parsing.
- Prefer defined DTOs/records at HTTP boundaries and typed domain objects for meaningful logic. Existing Map/JsonNode responses may remain until a coordinated migration; never expose secrets or arbitrary internal DB columns in new endpoints.
- Use package-private helpers where sensible. Avoid interfaces with one implementation unless a real integration/testing boundary requires one. Avoid generic BaseService, BaseRepository, unnecessary wrappers, and deep inheritance.
- Do not create empty folders or placeholder classes. Split a growing file by responsibility, not arbitrary line limits.
4. Java and SQL conventions
- Use four-space indentation, one public top-level class per file, one statement per line, braces for control flow, explicit imports, and meaningful names. Classes use PascalCase, methods/fields camelCase, constants UPPER_SNAKE_CASE.
- Prefer constructor injection and final dependencies. Avoid field injection, static mutable global state, unnecessary Lombok, and wildcard imports in new code.
- Prefer records for immutable transport/value objects. Use enums for stable domain states instead of scattered magic strings. Use UUID for persistent identifiers, Instant for domain timestamps, and BigDecimal for monetary values if costs are introduced.
- Keep methods focused. Use early guards for invalid state. Avoid chaining large transformations at the expense of readability. Do not catch Exception to silently ignore unexpected failures; contain exceptions at appropriate I/O boundaries and provide actionable, sanitized errors.
- Follow PostgreSQL snake_case table/column naming. Use bound parameters, explicit selected columns for public projections, FK/unique/check constraints for invariants, and indexes for demonstrated query paths. Avoid N+1 queries and fetching unbounded histories.
- Create a new numbered Flyway migration for each schema change. Never edit an applied migration or rely on application startup to mutate schema informally. Make migration changes safe for existing rows; test against PostgreSQL, not only an in-memory substitute.
5. REST API contract (shared with frontend)
- All routes begin /api, with plural resource paths and consistent names. Use nouns for CRUD; explicit POST actions are appropriate for generate, approve, and cancel. Never use GET to trigger a mutation or model call.
- GET reads (200); POST creates (201); asynchronous generation (202 with execution ID); PATCH partial updates (200, existing project/agent endpoints require full documented body); PUT replaces an editable draft and creates a revision (200); successful no-body commands (204).
- Use 400 for invalid payload, 404 for missing resource, 409 for state/revision conflicts, and 500 for unexpected backend failures. Use 401/403 only where auth exists. Do not return success with an error in the body.
- Use JSON for normal requests/responses; export returns text/markdown. Use UTC ISO-8601 timestamp strings and UUID strings. No response envelope for successful existing resources. Use { "message": "Safe actionable error" } at minimum; stable error codes are additive if needed. Avoid stack traces, SQL details, or provider secrets.
- Preserve current wire conventions: response resource fields are snake_case (current_id, approved_id, parent_id, input_tokens); request bodies and artifact JSON content are camelCase (expectedCurrentRevisionId, revisionId, requirementIds, acceptanceCriteria). Do not silently recase keys; use explicit DTO/mapping if standardizing in a future coordinated task.
- Stage values: REQUIREMENTS, TECHNICAL_PLAN, STORIES. Artifact states: NOT_STARTED, DRAFT, APPROVED, STALE. Execution states: QUEUED, RUNNING, SUCCEEDED, FAILED, CANCELED. Stable enum strings must match frontend types.
- Use expectedCurrentRevisionId for generate/draft and revisionId for approval. Null means no prior revision where allowed. Return 409 if the expected revision is stale.
- Existing endpoint definitions are in Api.java and README.md. Typical routes: /projects, /projects/{id}/stages/{stage}, /projects/{id}/stages/{stage}/generate, /draft, /approve, /revisions; /projects/{id}/executions, /executions/{id}, /executions/{id}/cancel; /agents, /providers, /projects/{id}/export.
- Add bounded pagination/filtering when list size requires it; preserve the current list response shape or coordinate a versioned change. Keep examples in the README current. Prefer OpenAPI once contract size justifies it; do not hand-maintain multiple conflicting specs.
6. Workflow, persistence and concurrency invariants
- Revisions are immutable; edits create a new revision and invalidate approval. Do not overwrite historical content or audit records.
- Downstream generation uses the exact approved upstream revision(s), not mutable drafts. Freeze inputs, agent configuration, and source references at enqueue time. Upstream changes invalidate dependent approvals and mark existing artifacts stale.
- Enforce prerequisites and approval rules on the server, not only in the UI. Validate required fields, unique IDs, requirement/decision references, story dependency cycles, and requirement coverage. Explicitly record accepted unresolved questions and deferred requirements.
- Keep project mutations in short transactions. Lock consistently on the project row (or an explicitly designed equivalent) and use the DB partial unique index to prevent duplicate active root executions. Do not hold DB transactions or locks during provider calls.
- Persist execution state and parent/child relationships. Publish generated artifacts only if frozen inputs and target revision still match current state. Preserve outdated results for history and avoid overwriting newer drafts.
- Make failure and restart recovery explicit. A failed run must not discard a usable prior draft. An optional reviewer failure must not turn a valid primary artifact into a lost result. A root success is not proof that a reviewer succeeded or that a revision was published.
- Treat model calls as potentially non-idempotent and billable; do not promise exactly-once provider execution. Default to manual retry; any automated retry must be bounded, classified, recorded, and justified. No infinite retries.
7. LLM integration and safety
- Keep provider-specific request/response translation in llm code, not controllers or project services. Keep the current mock mode and OpenAI-compatible gateway usable. Add provider adapters only as required.
- The mock mode must be deterministic and clearly identified as sample content. Never silently fall back to mock content after a real provider error.
- Validate model output as untrusted data before saving and approving. Use explicit output contracts, bounded context/output sizes, and deadlines. Do not execute generated shell commands or instructions embedded in project documents.
- Keep credentials server-side and out of repositories, API payloads, exception bodies, logs, and execution snapshots. Use trusted server-configured provider URLs, not arbitrary user-supplied URLs.
- Bind to localhost for this single-owner MVP. Do not add unauthenticated public exposure. Authentication, authorization, HTTPS and stronger secrets handling are prerequisites for shared/public deployment.
8. Comments, documentation and testing
- Prefer descriptive names, small functions, and clear data flow over comments. Do not narrate obvious code, repeat method names in Javadoc, leave commented-out implementations, or write verbose/generated banners.
- Comment only the non-obvious why: concurrency invariant, provider quirk, contract compatibility, or reason for a tradeoff. Explain public APIs in documentation, not redundant inline comments.
- Update README setup/config and API examples when they change. For material architecture decisions, add a short decision note with context, chosen option, and tradeoff. Use scoped TODOs only for concrete follow-ups with context.
- Test behavior with JUnit and Spring tests; mirror package structure. Test success, validation, 404/409, stale invalidation, duplicate generation, provider failure, interrupted jobs, reviewer failure, and stale completion. Use mock provider in automated tests; never require paid live calls or secrets by default.
- Use PostgreSQL integration tests for SQL/migration/transaction behavior where feasible. Test against the real contract, not mocked outcomes that cannot detect regressions.
- Run mvn test and mvn verify (when available); run the app with docker compose up -d and mvn spring-boot:run for milestone smoke tests. Verify create -> generate -> approve -> repeat -> export and a stale/change failure path. Do not change dependency versions merely to make a local build pass.
9. Definition of done
- Acceptance criteria met with minimal, consistent changes.
- API behavior, validation and concurrency invariants preserved.
- Relevant tests added/updated and run where possible.
- Migrations and documentation updated if needed; no leaked secrets or noisy comments.
- Frontend impact and compatibility explicitly checked.
- Final summary lists work completed, verification results (including unrun checks), assumptions and remaining limitations.