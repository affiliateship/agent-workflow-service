package com.aiworkflow.execution;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ExecutionController {
    private final ExecutionService service;

    ExecutionController(ExecutionService service) {
        this.service = service;
    }

    @GetMapping("/projects/{id}/executions")
    List<Map<String, Object>> runs(@PathVariable UUID id) {
        return service.runs(id);
    }

    @GetMapping("/executions/{id}")
    Map<String, Object> run(@PathVariable UUID id) {
        return service.run(id);
    }

    @PostMapping("/executions/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id) {
        service.cancel(id);
    }
}
