package com.aiworkflow.project;

import static com.aiworkflow.common.Requests.bad;

import com.aiworkflow.planning.ArtifactRepository;
import com.aiworkflow.planning.PlanningService;
import com.aiworkflow.planning.Stage;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ProjectService {
    private final ProjectRepository projects;
    private final ArtifactRepository artifacts;
    private final PlanningService planning;

    ProjectService(
            ProjectRepository projects, ArtifactRepository artifacts, PlanningService planning) {
        this.projects = projects;
        this.artifacts = artifacts;
        this.planning = planning;
    }

    List<Map<String, Object>> projects() {
        return projects.projects();
    }

    @Transactional
    public Map<String, Object> create(String name, String brief) {
        if (name == null || name.isBlank() || brief == null || brief.isBlank()) {
            bad("Name and brief are required");
        }
        UUID id = UUID.randomUUID();
        projects.insert(id, name.strip(), brief);
        artifacts.initialize(id);
        projects.event(id, null, "PROJECT_CREATED", Map.of());
        return project(id);
    }

    @Transactional
    public Map<String, Object> edit(UUID id, String name, String brief) {
        projects.lock(id);
        var p = projects.find(id);
        if (name == null || name.isBlank() || brief == null || brief.isBlank()) {
            bad("Name and brief are required");
        }
        boolean changed = !brief.equals(p.get("brief"));
        projects.update(id, name, brief, changed);
        if (changed) {
            artifacts.invalidateAll(id);
            projects.event(id, null, "BRIEF_CHANGED", Map.of());
        }
        return project(id);
    }

    Map<String, Object> project(UUID id) {
        var p = projects.find(id);
        p.put("stages", Arrays.stream(Stage.values()).map(s -> planning.stage(id, s)).toList());
        return p;
    }
}
