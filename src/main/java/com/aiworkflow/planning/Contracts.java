package com.aiworkflow.planning;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Contracts {
    public static String schema(Stage stage) {
        return switch (stage) {
            case REQUIREMENTS ->
                    """
{"summary":"...", "problem":"...", "goals":["..."], "targetUsers":["..."], "inScope":["..."], "outOfScope":["..."], "requirements":[{"id":"REQ-001","title":"...","description":"...","priority":"HIGH","acceptanceCriteria":["..."]}],"nonFunctional":["..."],"assumptions":["..."],"constraints":["..."],"openQuestions":["..."]}
""";
            case TECHNICAL_PLAN ->
                    """
{"architecture":"...","modules":["..."],"dataModel":["..."],"apis":["..."],"risks":["..."],"security":["..."],"implementationSequence":["..."],"decisions":[{"id":"TD-001","title":"...","rationale":"...","requirementIds":["REQ-001"]}],"openQuestions":["..."]}
""";
            case STORIES ->
                    """
{"stories":[{"id":"ST-001","title":"...","objective":"...","requirementIds":["REQ-001"],"technicalDecisionIds":["TD-001"],"acceptanceCriteria":["..."],"dependsOn":[],"priority":"HIGH","size":"S","notes":"..."}],"deferredRequirementIds":[]}
""";
        };
    }

    public static List<String> validate(
            Stage stage, JsonNode doc, JsonNode context, boolean approval) {
        List<String> errors = new ArrayList<>();
        if (doc == null || !doc.isObject()) {
            errors.add("Document must be a JSON object");
            return errors;
        }
        Map<String, JsonNode> items = new LinkedHashMap<>();
        Set<String> reqs = ids(context.path("upstream").path("REQUIREMENTS").path("requirements"));
        Set<String> decisions =
                ids(context.path("upstream").path("TECHNICAL_PLAN").path("decisions"));
        String key =
                switch (stage) {
                    case REQUIREMENTS -> "requirements";
                    case TECHNICAL_PLAN -> "decisions";
                    case STORIES -> "stories";
                };
        String prefix =
                switch (stage) {
                    case REQUIREMENTS -> "REQ-";
                    case TECHNICAL_PLAN -> "TD-";
                    case STORIES -> "ST-";
                };
        if (stage == Stage.REQUIREMENTS) {
            required(doc, errors, "summary", "problem");
            arrays(
                    doc,
                    errors,
                    "goals",
                    "targetUsers",
                    "inScope",
                    "outOfScope",
                    "nonFunctional",
                    "assumptions",
                    "constraints",
                    "openQuestions");
        } else if (stage == Stage.TECHNICAL_PLAN) {
            required(doc, errors, "architecture");
            arrays(
                    doc,
                    errors,
                    "modules",
                    "dataModel",
                    "apis",
                    "risks",
                    "security",
                    "implementationSequence",
                    "openQuestions");
        }
        if (!doc.path(key).isArray() || doc.path(key).isEmpty()) {
            errors.add(key + " must be a non-empty array");
        }
        Set<String> covered = new HashSet<>();
        for (JsonNode n : doc.path(key)) {
            String id = n.path("id").asText();
            if (!id.matches(prefix + "[0-9]+") || items.putIfAbsent(id, n) != null) {
                errors.add("Invalid/duplicate ID: " + id);
            }
            required(n, errors, "title");
            if (stage == Stage.REQUIREMENTS) {
                required(n, errors, "description", "priority");
                criteria(n, errors);
            }
            if (stage == Stage.TECHNICAL_PLAN) {
                required(n, errors, "rationale");
                refs(n, "requirementIds", reqs, errors);
            }
            if (stage == Stage.STORIES) {
                required(n, errors, "objective", "priority");
                criteria(n, errors);
                refs(n, "requirementIds", reqs, errors);
                refs(n, "technicalDecisionIds", decisions, errors);
                if (n.path("requirementIds").isEmpty()
                        && n.path("technicalDecisionIds").isEmpty()) {
                    errors.add(id + " has no source reference");
                }
                n.path("requirementIds").forEach(x -> covered.add(x.asText()));
            }
        }
        if (stage == Stage.STORIES) {
            for (JsonNode n : items.values()) {
                refs(n, "dependsOn", items.keySet(), errors);
            }
            Set<String> done = new HashSet<>(), visiting = new HashSet<>();
            for (String id : items.keySet()) {
                if (cycle(id, items, visiting, done)) {
                    errors.add("Story dependency cycle");
                    break;
                }
            }
            refs(doc, "deferredRequirementIds", reqs, errors);
            if (approval) {
                doc.path("deferredRequirementIds").forEach(x -> covered.add(x.asText()));
                for (String id : reqs) {
                    if (!covered.contains(id)) {
                        errors.add("Uncovered requirement: " + id);
                    }
                }
            }
        }
        return errors;
    }

    static Set<String> ids(JsonNode list) {
        Set<String> out = new HashSet<>();
        list.forEach(n -> out.add(n.path("id").asText()));
        return out;
    }

    static void required(JsonNode n, List<String> e, String... names) {
        for (String k : names) {
            if (!n.path(k).isTextual() || n.path(k).asText().isBlank()) {
                e.add("Missing text: " + k);
            }
        }
    }

    static void arrays(JsonNode n, List<String> e, String... names) {
        for (String k : names) {
            if (!n.path(k).isArray()) {
                e.add("Missing array: " + k);
            } else {
                for (JsonNode x : n.path(k)) {
                    if (!x.isTextual() || x.asText().isBlank()) {
                        e.add("Invalid text in " + k);
                    }
                }
            }
        }
    }

    static void criteria(JsonNode n, List<String> e) {
        arrays(n, e, "acceptanceCriteria");
        if (n.path("acceptanceCriteria").isEmpty()) {
            e.add("Acceptance criteria required");
        }
    }

    static void refs(JsonNode n, String key, Set<String> allowed, List<String> e) {
        if (!n.path(key).isArray()) {
            e.add("Missing array: " + key);
            return;
        }
        for (JsonNode x : n.path(key)) {
            if (!x.isTextual() || !allowed.contains(x.asText())) {
                e.add("Unknown " + key + ": " + x.asText());
            }
        }
    }

    static boolean cycle(
            String id, Map<String, JsonNode> items, Set<String> active, Set<String> done) {
        if (done.contains(id) || !items.containsKey(id)) {
            return false;
        }
        if (!active.add(id)) {
            return true;
        }
        for (JsonNode x : items.get(id).path("dependsOn")) {
            if (cycle(x.asText(), items, active, done)) {
                return true;
            }
        }
        active.remove(id);
        done.add(id);
        return false;
    }
}
