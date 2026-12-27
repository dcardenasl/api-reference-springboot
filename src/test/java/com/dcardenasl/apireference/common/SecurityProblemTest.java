package com.dcardenasl.apireference.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dcardenasl.apireference.common.error.GlobalExceptionHandler;
import com.dcardenasl.apireference.common.error.ProblemAccessDeniedHandler;
import com.dcardenasl.apireference.common.error.ProblemWriter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

@WebMvcTest(ProbeController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JsonConfig.class})
class SecurityProblemTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper jsonMapper;

    @Test
    void missingTokenIs401ProblemWithBearerChallenge() throws Exception {
        mvc.perform(get("/probe/items/7f9c24e8-3b1a-4c3e-9d0f-6a5b4c3d2e1f"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:unauthorized"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void accessDeniedIs403Problem() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new ProblemAccessDeniedHandler(new ProblemWriter(jsonMapper))
                .handle(new MockHttpServletRequest(), response, new AccessDeniedException("no"));
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(jsonMapper
                        .readTree(response.getContentAsString())
                        .get("type")
                        .asString())
                .isEqualTo("urn:api-reference:problem:forbidden");
    }
}
