package com.aiworkflow.project;

import com.aiworkflow.export.MarkdownExporter;
import com.aiworkflow.project.dto.ProjectBody;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ProjectController {
    private final ProjectService service;
    private final MarkdownExporter exporter;

    ProjectController(ProjectService service, MarkdownExporter exporter) {
        this.service = service;
        this.exporter = exporter;
    }

    @GetMapping("/projects")
    List<Map<String, Object>> projects() {
        return service.projects();
    }

    @PostMapping("/projects")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@RequestBody ProjectBody body) {
        return service.create(body.name(), body.brief());
    }

    @GetMapping("/projects/{id}")
    Map<String, Object> project(@PathVariable UUID id) {
        return service.project(id);
    }

    @PatchMapping("/projects/{id}")
    Map<String, Object> update(@PathVariable UUID id, @RequestBody ProjectBody body) {
        return service.edit(id, body.name(), body.brief());
    }

    @GetMapping(value = "/projects/{id}/export", produces = "text/markdown")
    String export(@PathVariable UUID id) {
        return exporter.export(id);
    }
}
