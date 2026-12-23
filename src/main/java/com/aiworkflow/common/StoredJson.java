package com.aiworkflow.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;

import org.springframework.stereotype.Component;

@Component
public class StoredJson {
    private final ObjectMapper json;

    StoredJson(ObjectMapper json) {
        this.json = json;
    }

    public JsonNode parse(Object value) {
        try {
            return value == null ? NullNode.getInstance() : json.readTree(value.toString());
        } catch (Exception e) {
            throw new IllegalStateException("Invalid stored JSON", e);
        }
    }

    public String encode(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }
}
