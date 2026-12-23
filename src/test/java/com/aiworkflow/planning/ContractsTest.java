package com.aiworkflow.planning;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

class ContractsTest {
    final ObjectMapper json = new ObjectMapper();

    @Test
    void rejectsEmptyDocument() throws Exception {
        assertFalse(
                Contracts.validate(
                                Stage.REQUIREMENTS, json.readTree("{}"), json.readTree("{}"), true)
                        .isEmpty());
    }

    @Test
    void blocksCyclicStories() throws Exception {
        var ctx =
                json.readTree(
                        "{\"upstream\":{\"REQUIREMENTS\":{\"requirements\":[{\"id\":\"REQ-001\"}]}}}");
        var doc = json.readTree(Contracts.schema(Stage.STORIES));
        var story = (com.fasterxml.jackson.databind.node.ObjectNode) doc.path("stories").get(0);
        story.putArray("dependsOn").add("ST-001");
        story.putArray("technicalDecisionIds");
        assertTrue(
                Contracts.validate(Stage.STORIES, doc, ctx, true)
                        .contains("Story dependency cycle"));
    }
}
