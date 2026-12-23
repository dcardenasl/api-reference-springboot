package com.dcardenasl.apireference.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
class StrictJsonTest {

    private static final String ID = "7f9c24e8-3b1a-4c3e-9d0f-6a5b4c3d2e1f";

    @Autowired
    MockMvc mvc;

    private ResultActions send(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions patchItem(String body) throws Exception {
        return mvc.perform(patch("/probe/items/" + ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @Test
    void unknownFieldIs422UnknownField() throws Exception {
        send("/probe/items", "{\"name\": \"abc\", \"color\": \"red\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:validation-error"))
                .andExpect(jsonPath("$.errors[0].field").value("color"))
                .andExpect(jsonPath("$.errors[0].code").value("unknown_field"));
    }

    @Test
    void stringIsNotCoercedToNumber() throws Exception {
        send("/probe/items", "{\"name\": \"abc\", \"price_cents\": \"100\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("price_cents"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
        send("/probe/counters", "{\"amount\": \"7\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("amount"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
    }

    @Test
    void floatIsNotCoercedToInteger() throws Exception {
        send("/probe/items", "{\"name\": \"abc\", \"price_cents\": 10.5}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("price_cents"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
    }

    @Test
    void numberIsNotCoercedToString() throws Exception {
        send("/probe/items", "{\"name\": 123}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
    }

    @Test
    void validBodyIsAccepted() throws Exception {
        send("/probe/items", "{\"name\": \"abc\", \"price_cents\": 100}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price_cents").value(100));
    }

    @Test
    void patchTellsAbsentFieldFromNull() throws Exception {
        patchItem("{\"name\": \"x\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name_present").value(true))
                .andExpect(jsonPath("$.description_present").value(false))
                .andExpect(jsonPath("$.description_null").value(false));
        patchItem("{\"description\": null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name_present").value(false))
                .andExpect(jsonPath("$.description_present").value(true))
                .andExpect(jsonPath("$.description_null").value(true));
        patchItem("{\"description\": \"text\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description_present").value(true))
                .andExpect(jsonPath("$.description_null").value(false));
    }

    @Test
    void emptyPatchIs422RequiredOnBody() throws Exception {
        patchItem("{}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("body"))
                .andExpect(jsonPath("$.errors[0].code").value("required"));
    }

    @Test
    void patchRejectsUnknownFieldsToo() throws Exception {
        patchItem("{\"nope\": 1}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].code").value("unknown_field"));
    }

    @Test
    void nulCharacterInABodyStringIs422InvalidFormat() throws Exception {
        send("/probe/items", "{\"name\": \"a\\u0000b\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
        patchItem("{\"description\": \"a\\u0000b\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("description"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
    }

    @Test
    void nulCharacterInAQueryParameterIs422InvalidFormat() throws Exception {
        for (String name : new String[] {"q", "sort"}) {
            mvc.perform(get("/probe/list").param(name, "a\u0000b"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.errors[0].field").value(name))
                    .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
        }
    }
}
