package com.aiworkflow.planning;

import com.aiworkflow.execution.ExecutionService;
import com.aiworkflow.planning.dto.Approve;
import com.aiworkflow.planning.dto.Draft;
import com.aiworkflow.planning.dto.Generate;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class PlanningController {
    private final PlanningService service;
    private final ExecutionService executions;

    PlanningController(PlanningService service, ExecutionService executions) {
        this.service = service;
        this.executions = executions;
    }

    @GetMapping("/projects/{id}/stages/{stage}")
    Map<String, Object> stage(@PathVariable UUID id, @PathVariable Stage stage) {
        return service.stage(id, stage);
    }

    @PutMapping("/projects/{id}/stages/{stage}/draft")
    Map<String, Object> draft(
            @PathVariable UUID id, @PathVariable Stage stage, @RequestBody Draft body) {
        return service.draft(id, stage, body.expectedCurrentRevisionId(), body.content());
    }

    @PostMapping("/projects/{id}/stages/{stage}/approve")
    Map<String, Object> approve(
            @PathVariable UUID id, @PathVariable Stage stage, @RequestBody Approve body) {
        return service.approve(id, stage, body.revisionId(), body.acceptQuestions());
    }

    @PostMapping("/projects/{id}/stages/{stage}/generate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Map<String, UUID> generate(
            @PathVariable UUID id, @PathVariable Stage stage, @RequestBody Generate body) {
        return Map.of(
                "id",
                executions.enqueue(id, stage, body.feedback(), body.expectedCurrentRevisionId()));
    }

    @GetMapping("/projects/{id}/stages/{stage}/revisions")
    List<Map<String, Object>> revisions(@PathVariable UUID id, @PathVariable Stage stage) {
        return service.revisions(id, stage);
    }
}
