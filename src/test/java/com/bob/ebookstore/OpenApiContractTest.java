package com.bob.ebookstore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * Contract test: the hand written specification (api/openapi.yaml) and the documentation generated from the
 * running code (/v3/api-docs) must describe the same operations, parameters, bodies and success codes.
 */
class OpenApiContractTest extends AbstractIntegrationTest {

    private static final Set<String> METHODS = Set.of("get", "post", "put", "delete", "patch");

    @SuppressWarnings("unchecked")
    @Test
    void generatedDocumentationMatchesTheSpecification() throws Exception {
        Map<String, Object> spec;
        try (InputStream in = Files.newInputStream(Path.of("api", "openapi.yaml"))) {
            spec = new Yaml().load(in);
        }
        String json = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        Map<String, Object> actual = new ObjectMapper().readValue(json, Map.class);

        Map<String, Operation> expectedOps = operations(spec);
        Map<String, Operation> actualOps = operations(actual);

        List<String> problems = new ArrayList<>();
        for (String key : expectedOps.keySet()) {
            Operation e = expectedOps.get(key);
            Operation a = actualOps.get(key);
            if (a == null) {
                problems.add("missing in application: " + key);
                continue;
            }
            if (!e.operationId().equals(a.operationId())) {
                problems.add(key + ": operationId " + a.operationId() + " (application) vs " + e.operationId());
            }
            if (!e.parameters().equals(a.parameters())) {
                problems.add(key + ": parameters " + a.parameters() + " (application) vs " + e.parameters());
            }
            if (e.hasBody() != a.hasBody()) {
                problems.add(key + ": request body present=" + a.hasBody() + " (application) vs " + e.hasBody());
            }
            if (!e.successCodes().equals(a.successCodes())) {
                problems.add(key + ": success codes " + a.successCodes() + " (application) vs " + e.successCodes());
            }
        }
        for (String key : actualOps.keySet()) {
            if (!expectedOps.containsKey(key)) {
                problems.add("not in the specification: " + key);
            }
        }
        assertThat(problems).as("differences between api/openapi.yaml and /v3/api-docs").isEmpty();
        assertThat(expectedOps).hasSize(22);
    }

    // ------------------------------------------------------------------ reading both documents the same way
    private record Operation(String operationId, Set<String> parameters, boolean hasBody, Set<String> successCodes) {
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Operation> operations(Map<String, Object> doc) {
        Map<String, Operation> result = new TreeMap<>();
        Map<String, Object> paths = (Map<String, Object>) doc.get("paths");
        for (var pathEntry : paths.entrySet()) {
            Map<String, Object> item = (Map<String, Object>) pathEntry.getValue();
            List<Object> shared = (List<Object>) item.getOrDefault("parameters", List.of());
            for (var opEntry : item.entrySet()) {
                if (!METHODS.contains(opEntry.getKey())) {
                    continue;
                }
                Map<String, Object> op = (Map<String, Object>) opEntry.getValue();
                Set<String> params = new TreeSet<>();
                List<Object> all = new ArrayList<>(shared);
                all.addAll((List<Object>) op.getOrDefault("parameters", List.of()));
                for (Object p : all) {
                    Map<String, Object> resolved = resolve(doc, (Map<String, Object>) p);
                    params.add(resolved.get("in") + ":" + resolved.get("name")
                            + (Boolean.TRUE.equals(resolved.get("required")) ? "*" : ""));
                }
                Set<String> success = new TreeSet<>();
                for (Object code : ((Map<String, Object>) op.get("responses")).keySet()) {
                    if (String.valueOf(code).startsWith("2")) {
                        success.add(String.valueOf(code));
                    }
                }
                result.put(opEntry.getKey().toUpperCase() + " " + pathEntry.getKey(),
                        new Operation((String) op.get("operationId"), params, op.containsKey("requestBody"), success));
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> resolve(Map<String, Object> doc, Map<String, Object> node) {
        Object ref = node.get("$ref");
        if (ref == null) {
            return node;
        }
        Object current = doc;
        for (String part : ((String) ref).substring(2).split("/")) {
            current = ((Map<String, Object>) current).get(part);
        }
        return (Map<String, Object>) current;
    }
}
