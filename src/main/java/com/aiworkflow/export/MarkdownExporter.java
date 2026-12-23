package com.aiworkflow.export;

import com.aiworkflow.planning.PlanningService;
import com.aiworkflow.planning.Stage;
import com.aiworkflow.project.ProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
public class MarkdownExporter {
    private final ProjectRepository projects;
    private final PlanningService planning;

    MarkdownExporter(ProjectRepository projects, PlanningService planning) {
        this.projects = projects;
        this.planning = planning;
    }

    public String export(UUID p) {
        var b = new StringBuilder("# " + projects.find(p).get("name") + "\n");
        for (Stage s : Stage.values()) {
            var a = planning.stage(p, s);
            b.append("\n## ").append(s.name()).append("\n");
            if (!"APPROVED".equals(a.get("state"))) {
                b.append("Not approved.\n");
                continue;
            }
            var r = (Map<?, ?>) a.get("current");
            b.append("Revision ")
                    .append(r.get("number"))
                    .append(" (")
                    .append(r.get("id"))
                    .append(")\n\n");
            markdown(b, (JsonNode) r.get("content"), 0);
        }
        return b.toString();
    }

    void markdown(StringBuilder b, JsonNode node, int depth) {
        if (node.isObject()) {
            node.fields()
                    .forEachRemaining(
                            e -> {
                                b.append("  ".repeat(depth))
                                        .append("- **")
                                        .append(e.getKey())
                                        .append("**: ");
                                if (e.getValue().isValueNode()) {
                                    b.append(e.getValue().asText()).append("\n");
                                } else {
                                    b.append("\n");
                                    markdown(b, e.getValue(), depth + 1);
                                }
                            });
        } else if (node.isArray()) {
            for (JsonNode x : node) {
                if (x.isValueNode()) {
                    b.append("  ".repeat(depth)).append("- ").append(x.asText()).append("\n");
                } else {
                    b.append("  ".repeat(depth)).append("-\n");
                    markdown(b, x, depth + 1);
                }
            }
        }
    }
}
