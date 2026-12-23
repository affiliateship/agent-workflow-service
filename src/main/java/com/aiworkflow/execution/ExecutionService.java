package com.aiworkflow.execution;

import static com.aiworkflow.common.Requests.conflict;

import com.aiworkflow.agent.AgentService;
import com.aiworkflow.llm.LlmGateway;
import com.aiworkflow.planning.PlanningService;
import com.aiworkflow.planning.Stage;
import com.aiworkflow.project.ProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ExecutionService {
    private final ExecutionRepository executions;
    private final ProjectRepository projects;
    private final PlanningService planning;
    private final AgentService agents;

    ExecutionService(
            ExecutionRepository executions,
            ProjectRepository projects,
            PlanningService planning,
            AgentService agents) {
        this.executions = executions;
        this.projects = projects;
        this.planning = planning;
        this.agents = agents;
    }

    @Transactional
    public UUID enqueue(UUID p, Stage s, String feedback, UUID expected) {
        projects.lock(p);
        planning.checkTarget(p, s, expected);
        if (executions.active(p)) {
            conflict("A generation is already active");
        }
        var context = planning.context(p, s, feedback, true);
        UUID id = executions.enqueue(p, s, agents.snapshot(s), context);
        projects.event(p, s, "RUN_QUEUED", Map.of("runId", id));
        return id;
    }

    @Transactional
    public void cancel(UUID id) {
        if (!executions.cancel(id)) {
            conflict("Only queued runs can be canceled");
        }
    }

    @Transactional
    public UUID claim() {
        return executions.claim();
    }

    @Transactional
    public void recover() {
        executions.recover();
    }

    Map<String, Object> run(UUID id) {
        return executions.run(id);
    }

    List<Map<String, Object>> runs(UUID p) {
        return executions.runs(p);
    }

    @Transactional
    public UUID child(UUID p, Stage s, UUID parent, JsonNode agent, JsonNode c) {
        return executions.child(p, s, parent, agent, c);
    }

    @Transactional
    public void finishChild(UUID id, LlmGateway.Result r) {
        executions.finishChild(id, r);
    }

    @Transactional
    public void fail(UUID id, String message) {
        executions.fail(id, message);
    }

    @Transactional
    public void finish(UUID id, LlmGateway.Result r, String warning) {
        var run = run(id);
        UUID p = (UUID) run.get("project_id");
        Stage s = Stage.valueOf(run.get("stage").toString());
        projects.lock(p);
        JsonNode frozen = (JsonNode) run.get("context");
        var fresh = planning.context(p, s, "", false);
        boolean valid =
                List.of("refs", "briefVersion", "target").stream()
                        .allMatch(k -> frozen.path(k).equals(fresh.path(k)));
        if (valid) {
            planning.publish(p, s, r.content(), frozen, "AGENT", id);
        }
        String detail =
                valid
                        ? warning
                        : "Inputs changed; output retained without publishing"
                                + (warning == null ? "" : "; " + warning);
        executions.finish(id, r, valid, detail);
    }
}
