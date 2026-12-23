package com.aiworkflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties =
                "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
@AutoConfigureMockMvc
class OpenApiTest {
    @MockitoBean JdbcTemplate database;

    @Test
    void swaggerLoadsTheWorkflowApi(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(get("/api/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/api/swagger-ui/index.html"));
        mvc.perform(get("/api/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("/api/v3/api-docs"));
        mvc.perform(get("/api/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/projects'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/agents/{id}'].patch").exists())
                .andExpect(
                        jsonPath(
                                        "$.paths['/api/projects/{id}/stages/{stage}/generate'].post.responses['202']")
                                .exists())
                .andExpect(
                        jsonPath("$.paths['/api/executions/{id}/cancel'].post.responses['204']")
                                .exists())
                .andExpect(
                        jsonPath(
                                        "$.components.schemas.Generate.properties.expectedCurrentRevisionId.format")
                                .value("uuid"));
    }
}
