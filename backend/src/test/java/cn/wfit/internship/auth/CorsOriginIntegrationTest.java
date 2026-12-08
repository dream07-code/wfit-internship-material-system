package cn.wfit.internship.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.profiles.active=demo")
@AutoConfigureMockMvc
class CorsOriginIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void localDevelopmentOriginsCanLogin() throws Exception {
        for (String origin : new String[]{"http://localhost:5173", "http://127.0.0.1:5173"}) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .header("Origin", origin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                     {"username":"college01","password":"Demo@123456"}
                                     """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(header().string("Access-Control-Allow-Origin", origin));
        }
    }
}
