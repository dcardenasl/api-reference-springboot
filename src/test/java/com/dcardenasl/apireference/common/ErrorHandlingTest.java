package com.dcardenasl.apireference.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dcardenasl.apireference.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(ProbeController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, JsonConfig.class})
class ErrorHandlingTest {

    private static final String PROBLEM = "application/problem+json";

    @Autowired
    MockMvc mvc;

    private ResultActions send(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void malformedJsonIs400Problem() throws Exception {
        send("/probe/items", "{\"name\": ")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:bad-request"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void bodyThatIsNotAnObjectIs400() throws Exception {
        send("/probe/items", "[1,2]").andExpect(status().isBadRequest());
        send("/probe/items", "\"text\"").andExpect(status().isBadRequest());
    }

    @Test
    void missingBodyIs400() throws Exception {
        mvc.perform(post("/probe/items").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM));
    }

    @Test
    void nonJsonContentTypeIs400NotUnsupportedMediaType() throws Exception {
        mvc.perform(post("/probe/items").contentType(MediaType.TEXT_PLAIN).content("name=x"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:bad-request"));
    }

    @Test
    void pathIdThatIsNotAUuidIs404() throws Exception {
        mvc.perform(get("/probe/items/not-a-uuid"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:not-found"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void validUuidPathIdIsAccepted() throws Exception {
        mvc.perform(get("/probe/items/7f9c24e8-3b1a-4c3e-9d0f-6a5b4c3d2e1f")).andExpect(status().isOk());
    }

    @Test
    void unknownRouteIs404Problem() throws Exception {
        mvc.perform(get("/probe/nothing-here"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:not-found"));
    }

    @Test
    void validationFailureIs422WithFieldCodes() throws Exception {
        send("/probe/items", "{\"price_cents\": -1}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:validation-error"))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.errors[?(@.field=='name')].code").value("required"))
                .andExpect(jsonPath("$.errors[?(@.field=='price_cents')].code").value("out_of_range"));
    }

    @Test
    void sizeConstraintsGiveTooShortAndTooLong() throws Exception {
        send("/probe/items", "{\"name\": \"a\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].code").value("too_short"));
        send("/probe/items", "{\"name\": \"abcdefgh\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].code").value("too_long"));
    }

    @Test
    void queryParameterOfTheWrongTypeIs422() throws Exception {
        mvc.perform(get("/probe/typed").param("number", "abc"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("number"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
    }

    @Test
    void missingRequiredQueryParameterIs422() throws Exception {
        mvc.perform(get("/probe/typed"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("number"))
                .andExpect(jsonPath("$.errors[0].code").value("required"));
    }

    @Test
    void unexpectedExceptionIs500WithoutDetails() throws Exception {
        mvc.perform(get("/probe/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:internal-error"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secrets"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/home"))))
                .andExpect(
                        content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Exception"))));
    }
}
