package com.aiworkflow.agent;

import com.aiworkflow.agent.dto.AgentBody;
import com.aiworkflow.llm.LlmGateway;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class AgentController {
    private final AgentService service;
    private final LlmGateway llm;

    AgentController(AgentService service, LlmGateway llm) {
        this.service = service;
        this.llm = llm;
    }

    @GetMapping("/agents")
    List<Map<String, Object>> agents() {
        return service.agents();
    }

    @PostMapping("/agents")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> createAgent(@RequestBody AgentBody body) {
        if (body.stage() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Stage required");
        }
        return service.addReviewer(body.stage(), body.name(), body.prompt(), body.model());
    }

    @PatchMapping("/agents/{id}")
    Map<String, Object> updateAgent(@PathVariable UUID id, @RequestBody AgentBody body) {
        return service.updateAgent(
                id, body.name(), body.prompt(), body.model(), body.enabled(), body.reviewerId());
    }

    @GetMapping("/providers")
    Map<String, String> providers() {
        return llm.info();
    }
}
