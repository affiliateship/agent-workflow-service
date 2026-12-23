package com.aiworkflow.execution;

import com.aiworkflow.llm.LlmGateway;
import com.aiworkflow.planning.Contracts;
import com.aiworkflow.planning.Stage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
class Worker {
    final ExecutionService svc;
    final LlmGateway llm;
    volatile boolean ready;

    Worker(ExecutionService svc, LlmGateway llm) {
        this.svc = svc;
        this.llm = llm;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recover() {
        svc.recover();
        ready = true;
    }

    @Scheduled(fixedDelay = 1000)
    public void poll() {
        if (!ready) {
            return;
        }
        UUID id = svc.claim();
        if (id == null) {
            return;
        }
        try {
            var run = svc.run(id);
            Stage stage = Stage.valueOf(run.get("stage").toString());
            JsonNode agent = (JsonNode) run.get("agent_snapshot"),
                    context = (JsonNode) run.get("context");
            var result = llm.generate(stage, agent, context, false);
            var errors = Contracts.validate(stage, result.content(), context, false);
            if (!errors.isEmpty()) {
                svc.fail(id, "Invalid response: " + String.join("; ", errors));
                return;
            }
            String warning = null;
            if (agent.hasNonNull("reviewer")) {
                var reviewer = agent.path("reviewer");
                ObjectNode childContext = (ObjectNode) context.deepCopy();
                childContext.set("draft", result.content());
                UUID child =
                        svc.child((UUID) run.get("project_id"), stage, id, reviewer, childContext);
                try {
                    var review = llm.generate(stage, reviewer, childContext, true);
                    if (review.content() == null || !review.content().path("findings").isArray()) {
                        throw new IllegalStateException("Invalid review");
                    }
                    svc.finishChild(child, review);
                } catch (Exception ignored) {
                    svc.fail(child, "Reviewer failed");
                    warning = "Reviewer failed; primary draft retained";
                }
            }
            svc.finish(id, result, warning);
        } catch (Exception e) {
            String msg =
                    e instanceof IllegalStateException
                                    && e.getMessage() != null
                                    && e.getMessage().startsWith("Provider HTTP ")
                            ? e.getMessage()
                            : "Generation failed. Check provider configuration and try again.";
            svc.fail(id, msg);
        }
    }
}
