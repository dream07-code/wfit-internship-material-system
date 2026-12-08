package cn.wfit.internship;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiIntegrationTest {

    private static final List<String> REQUIRED_PATHS = List.of(
            "/api/v1/auth/login",
            "/api/v1/submissions",
            "/api/v1/submissions/{id}/versions",
            "/api/v1/audits/{submissionId}/approve",
            "/api/v1/audits/{submissionId}/return",
            "/api/v1/notices"
    );

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void openApiContainsProtectedBusinessEndpoints() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())

                .andReturn();

        JsonNode document = objectMapper.readTree(result.getResponse().getContentAsString());
        assertTrue(document.path("openapi").asText().startsWith("3."), "unsupported OpenAPI version");
        JsonNode paths = document.path("paths");
        for (String requiredPath : REQUIRED_PATHS) {
            assertTrue(paths.has(requiredPath), "missing OpenAPI path: " + requiredPath);
        }

        JsonNode bearer = document.path("components").path("securitySchemes").path("bearerAuth");
        assertEquals("http", bearer.path("type").asText());
        assertEquals("bearer", bearer.path("scheme").asText());

        JsonNode globalSecurity = document.path("security");
        assertTrue(globalSecurity.isArray() && globalSecurity.size() > 0,
                "global bearer security is missing");
        boolean declaresBearer = false;
        for (JsonNode requirement : globalSecurity) {
            if (requirement.has("bearerAuth")) {
                declaresBearer = true;
                break;
            }
        }
        assertTrue(declaresBearer, "global security does not declare bearerAuth");
    }
}
