package com.aiworkflow.planning.dto;

import java.util.UUID;

public record Generate(String feedback, UUID expectedCurrentRevisionId) {}
