package com.aiworkflow.llm;

import com.aiworkflow.planning.Stage;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class LlmGateway {
    public record Result(JsonNode content, Integer inputTokens, Integer outputTokens) {}

    private final String mode, defaultModel;
    private final MockClient mock;
    private final OpenAiCompatibleClient openAi;

    LlmGateway(
            MockClient mock,
            OpenAiCompatibleClient openAi,
            @Value("${workflow.provider.mode}") String mode,
            @Value("${workflow.provider.model}") String model) {
        this.mock = mock;
        this.openAi = openAi;
        this.mode = mode;
        this.defaultModel = model;
    }

    public Map<String, String> info() {
        return Map.of("mode", mode, "defaultModel", defaultModel);
    }

    public Result generate(Stage stage, JsonNode agent, JsonNode context, boolean review)
            throws Exception {
        return switch (mode) {
            case "mock" -> new Result(mock.generate(stage, context, review), null, null);
            case "openai-compatible" ->
                    openAi.generate(stage, agent, context, review, defaultModel);
            default -> throw new IllegalStateException("Configure LLM_MODE and LLM_BASE_URL");
        };
    }
}
