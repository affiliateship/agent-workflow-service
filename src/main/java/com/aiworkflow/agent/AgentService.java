package com.aiworkflow.agent;

import static com.aiworkflow.common.Requests.bad;

import com.aiworkflow.planning.Stage;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AgentService {
    private final AgentRepository agents;

    AgentService(AgentRepository agents) {
        this.agents = agents;
    }

    List<Map<String, Object>> agents() {
        return agents.agents();
    }

    @Transactional
    public Map<String, Object> updateAgent(
            UUID id, String name, String prompt, String model, boolean enabled, UUID reviewer) {
        var agent = agents.find(id);
        if (name == null || name.isBlank() || prompt == null || prompt.isBlank()) {
            bad("Name and prompt required");
        }
        boolean primary = "PRIMARY".equals(agent.get("role"));
        if (primary && !enabled) {
            bad("Primary agent cannot be disabled");
        }
        if (reviewer != null) {
            var child = agents.find(reviewer);
            if (!primary
                    || !"REVIEWER".equals(child.get("role"))
                    || !agent.get("stage").equals(child.get("stage"))) {
                bad("Reviewer must belong to the same stage");
            }
        }
        agents.update(id, name, prompt, model, enabled, reviewer);
        return agents.find(id);
    }

    @Transactional
    public Map<String, Object> addReviewer(Stage s, String name, String prompt, String model) {
        if (name == null || name.isBlank() || prompt == null || prompt.isBlank()) {
            bad("Name and prompt required");
        }
        UUID id = UUID.randomUUID();
        agents.insert(id, s, name, prompt, model);
        return agents.find(id);
    }

    public Map<String, Object> snapshot(Stage s) {
        var primary = agents.primary(s);
        if (primary.get("reviewer_id") != null) {
            var child = agents.find(primary.get("reviewer_id"));
            if (Boolean.TRUE.equals(child.get("enabled"))) {
                primary.put("reviewer", child);
            }
        }
        return primary;
    }
}
