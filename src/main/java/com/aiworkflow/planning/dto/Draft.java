package com.aiworkflow.planning.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.UUID;

public record Draft(UUID expectedCurrentRevisionId, JsonNode content) {}
