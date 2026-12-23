# Workflow backend

Java 21, Spring Boot, PostgreSQL, Flyway. The implementation uses Spring JDBC instead of JPA to keep JSONB storage, explicit locking, and queue claiming straightforward.

## Start locally

Requires Java 21, Maven 3.9+, and Docker.
```bash
docker compose up -d
mvn test
mvn spring-boot:run
```
The API listens on 127.0.0.1:8080. Default provider is a deterministic **demo** generator, not real AI. Start the separate UI to drive the full workflow.

For an OpenAI-compatible provider, set these environment variables in your shell before starting:
```bash
export LLM_MODE=openai-compatible
export LLM_BASE_URL=https://YOUR_TRUSTED_PROVIDER/v1
export LLM_API_KEY=YOUR_KEY
export LLM_MODEL=YOUR_MODEL
mvn spring-boot:run
```
The URL is the base path, not the chat completions endpoint. Never commit credentials. Check your provider supports chat completions, max_tokens, and JSON text responses. This starter uses one configured endpoint; agent-level model overrides are supported. For additional provider protocols, extend the gateway. Calls are bounded to 120 seconds; failed jobs are manually rerun.

## Swagger UI

With the backend running, open [Swagger UI](http://127.0.0.1:8080/api/swagger-ui.html) or download the [OpenAPI JSON](http://127.0.0.1:8080/api/v3/api-docs). Springdoc generates the specification from the controllers and request records. Existing map-based responses have generic schemas.

**Try it out** sends requests to the running backend. Use mock mode for a demo. Start with `POST /api/projects`, copy the returned `id`, and generate `REQUIREMENTS` with `{"feedback":"","expectedCurrentRevisionId":null}`. Poll `GET /api/executions/{id}` with the execution ID. Once published, read the stage and use its `current_id` as `revisionId` for approval.

## Source layout

Under `src/main/java/com/aiworkflow`, the `project`, `planning`, `agent`, and `execution` packages each contain their controller, service, and JDBC repository. Request records live in each domain's `dto` package where needed. The execution worker calls the provider clients through `llm/LlmGateway`. Markdown rendering lives in `export` and shared error handling and JSON persistence helpers live in `common`.

## API contract

All paths are prefixed with /api. Stages are REQUIREMENTS, TECHNICAL_PLAN, STORIES. Snake_case keys on returned DB records; camelCase keys on request bodies.

- GET/POST /projects; POST body {name,brief}
- GET/PATCH /projects/{id}; PATCH body {name,brief}
- GET /projects/{id}/stages/{stage}
- POST /projects/{id}/stages/{stage}/generate {feedback,expectedCurrentRevisionId}
- PUT /projects/{id}/stages/{stage}/draft {content,expectedCurrentRevisionId}
- POST /projects/{id}/stages/{stage}/approve {revisionId,acceptQuestions}
- GET /projects/{id}/stages/{stage}/revisions
- GET /projects/{id}/executions; GET /executions/{id}; POST /executions/{id}/cancel
- GET/POST /agents; PATCH /agents/{id}; body {name,prompt,model,enabled,reviewerId,stage}
- GET /providers; GET /projects/{id}/export

Expected revision is null for first generation or manual draft. The prior stage must be approved. Approval of backlog treats explicit deferredRequirementIds as user-accepted deferrals; inspect them before approving.

## Limitations and next steps
Local single-owner, single-instance MVP. No production authentication, simultaneous providers, automatic model retries, exact cost reporting or paginated API. Generated IDs are validated, not server-normalized. JSON validation covers main fields, relationships, coverage and cycles; richer field-level validation is a follow-up. Mock artifacts are demonstrative placeholders. Run Maven tests and complete the smoke checklist with a real database and provider before deployment.
