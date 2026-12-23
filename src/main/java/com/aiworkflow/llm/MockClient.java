package com.aiworkflow.llm;

import com.aiworkflow.planning.Contracts;
import com.aiworkflow.planning.Stage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MockClient {
    private final ObjectMapper json;

    MockClient(ObjectMapper json) {
        this.json = json;
    }

    JsonNode generate(Stage s, JsonNode context, boolean review) throws Exception {
        if (review) {
            return json.readTree(
                    "{\"findings\":[\"Demo review only. Replace with real provider for meaningful"
                            + " feedback.\"]}");
        }
        ObjectNode doc = (ObjectNode) json.readTree(Contracts.schema(s));
        switch (s) {
            case REQUIREMENTS -> {
                doc.put("summary", "DEMO planning output: " + context.path("brief").asText());
                doc.put("problem", "Replace with a validated product problem.");
                for (String key :
                        List.of(
                                "goals",
                                "targetUsers",
                                "inScope",
                                "outOfScope",
                                "nonFunctional",
                                "assumptions",
                                "constraints",
                                "openQuestions")) {
                    doc.putArray(key).add("Demo: refine " + key);
                }
                ObjectNode req = (ObjectNode) doc.path("requirements").get(0);
                req.put("title", "Create the core workflow");
                req.put("description", "Support the primary product task described in the brief.");
                req.putArray("acceptanceCriteria").add("The user can complete the core task.");
            }
            case TECHNICAL_PLAN -> {
                doc.put("architecture", "DEMO: one application and a relational database.");
                for (String key :
                        List.of(
                                "modules",
                                "dataModel",
                                "apis",
                                "risks",
                                "security",
                                "implementationSequence",
                                "openQuestions")) {
                    doc.putArray(key).add("Demo: refine " + key);
                }
                ObjectNode d = (ObjectNode) doc.path("decisions").get(0);
                d.put("title", "Use one service");
                d.put("rationale", "Keep the initial deployment simple.");
                var refs = d.putArray("requirementIds");
                context.path("upstream")
                        .path("REQUIREMENTS")
                        .path("requirements")
                        .forEach(x -> refs.add(x.path("id").asText()));
            }
            case STORIES -> {
                var stories = doc.putArray("stories");
                int i = 0;
                for (JsonNode req :
                        context.path("upstream").path("REQUIREMENTS").path("requirements")) {
                    var item = stories.addObject();
                    item.put("id", String.format("ST-%03d", ++i));
                    item.put("title", req.path("title").asText());
                    item.put("objective", req.path("description").asText());
                    item.putArray("requirementIds").add(req.path("id").asText());
                    item.putArray("technicalDecisionIds");
                    item.set("acceptanceCriteria", req.path("acceptanceCriteria"));
                    item.putArray("dependsOn");
                    item.put("priority", "HIGH");
                    item.put("size", "S");
                    item.put("notes", "Demo story. Refine before implementation.");
                }
            }
        }
        return doc;
    }
}
