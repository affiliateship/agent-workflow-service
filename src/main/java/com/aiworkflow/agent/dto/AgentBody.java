package com.aiworkflow.agent.dto;

import com.aiworkflow.planning.Stage;

import java.util.UUID;

public record AgentBody(
        String name, String prompt, String model, boolean enabled, UUID reviewerId, Stage stage) {}
