package cn.wfit.internship.common;

import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    @Test
    void appExceptionUsesDocumentedEnvelope() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new FailingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(get("/test/business-rule"))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.code").value(42200))
                .andExpect(jsonPath("$.message").value("business rule failed"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @RestController
    static class FailingController {

        @GetMapping("/test/business-rule")
        String fail() {
            throw new AppException(42200, "business rule failed");
        }
    }
}
