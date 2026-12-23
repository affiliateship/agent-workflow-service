package com.aiworkflow.planning.dto;

import java.util.UUID;

public record Approve(UUID revisionId, boolean acceptQuestions) {}
