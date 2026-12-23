package com.aiworkflow.planning;

import static com.aiworkflow.common.Requests.bad;
import static com.aiworkflow.common.Requests.conflict;

import com.aiworkflow.project.ProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class PlanningService {
    private final ArtifactRepository artifacts;
    private final ProjectRepository projects;
    private final ObjectMapper json;

    PlanningService(ArtifactRepository artifacts, ProjectRepository projects, ObjectMapper json) {
        this.artifacts = artifacts;
        this.projects = projects;
        this.json = json;
    }

    public Map<String, Object> stage(UUID id, Stage s) {
        var a = artifacts.artifact(id, s);
        var cur = (UUID) a.get("current_id");
        boolean stale = (boolean) a.get("stale");
        a.put(
                "state",
                cur == null
                        ? "NOT_STARTED"
                        : stale
                                ? "STALE"
                                : cur.equals(a.get("approved_id")) ? "APPROVED" : "DRAFT");
        a.put("current", cur == null ? null : artifacts.revision(cur));
        return a;
    }

    public ObjectNode context(UUID id, Stage s, String feedback, boolean requireApproval) {
        var p = projects.find(id);
        ObjectNode c = json.createObjectNode();
        c.put("brief", p.get("brief").toString());
        c.put("briefVersion", ((Number) p.get("brief_version")).intValue());
        var a = artifacts.artifact(id, s);
        c.set("target", json.valueToTree(a.get("current_id")));
        c.set(
                "previous",
                a.get("current_id") == null
                        ? NullNode.getInstance()
                        : json.valueToTree(
                                artifacts.revision((UUID) a.get("current_id")).get("content")));
        c.put("feedback", feedback == null ? "" : feedback);
        ObjectNode refs = c.putObject("refs"), upstream = c.putObject("upstream");
        for (Stage prev : Stage.values()) {
            if (prev.ordinal() >= s.ordinal()) {
                break;
            }
            var pa = artifacts.artifact(id, prev);
            UUID approved = (UUID) pa.get("approved_id");
            if (approved == null
                    || !approved.equals(pa.get("current_id"))
                    || (boolean) pa.get("stale")) {
                if (requireApproval) {
                    conflict("Approve " + prev + " first");
                }
                continue;
            }
            refs.put(prev.name(), approved.toString());
            upstream.set(
                    prev.name(), json.valueToTree(artifacts.revision(approved).get("content")));
        }
        return c;
    }

    void expected(Map<String, Object> a, UUID expected) {
        if (!Objects.equals(a.get("current_id"), expected)) {
            conflict("Draft changed; reload");
        }
    }

    void validate(Stage s, JsonNode doc, JsonNode c, boolean approval) {
        var errors = Contracts.validate(s, doc, c, approval);
        if (!errors.isEmpty()) {
            bad(String.join("; ", errors));
        }
    }

    @Transactional
    public Map<String, Object> draft(UUID p, Stage s, UUID expected, JsonNode doc) {
        projects.lock(p);
        expected(artifacts.artifact(p, s), expected);
        var c = context(p, s, "", true);
        validate(s, doc, c, false);
        publish(p, s, doc, c, "HUMAN", null);
        return stage(p, s);
    }

    @Transactional
    public Map<String, Object> approve(UUID p, Stage s, UUID id, boolean acceptQuestions) {
        projects.lock(p);
        var a = artifacts.artifact(p, s);
        expected(a, id);
        if (id == null || (boolean) a.get("stale")) {
            conflict("No current non-stale draft");
        }
        var c = context(p, s, "", true);
        JsonNode doc = json.valueToTree(artifacts.revision(id).get("content"));
        validate(s, doc, c, true);
        if (!doc.path("openQuestions").isEmpty() && !acceptQuestions) {
            bad("Accept or resolve open questions before approval");
        }
        artifacts.approve(p, s, id);
        projects.event(
                p, s, "APPROVED", Map.of("revisionId", id, "acceptedQuestions", acceptQuestions));
        return stage(p, s);
    }

    public UUID publish(UUID p, Stage s, JsonNode doc, JsonNode c, String author, UUID run) {
        UUID id = UUID.randomUUID();
        ObjectNode sources = json.createObjectNode();
        sources.set("refs", c.path("refs"));
        sources.set("briefVersion", c.path("briefVersion"));
        artifacts.insert(id, p, s, doc, sources, author, run);
        artifacts.invalidate(p, s);
        projects.event(p, s, "DRAFT_CREATED", Map.of("revisionId", id));
        return id;
    }

    public void checkTarget(UUID p, Stage s, UUID expected) {
        expected(artifacts.artifact(p, s), expected);
    }

    List<Map<String, Object>> revisions(UUID p, Stage s) {
        return artifacts.revisions(p, s);
    }
}
