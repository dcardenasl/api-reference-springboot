package com.dcardenasl.apireference.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dcardenasl.apireference.auth.AccessTokenIssuer;
import com.dcardenasl.apireference.common.JsonConfig;
import com.dcardenasl.apireference.common.JwtConfig;
import com.dcardenasl.apireference.common.SecurityConfig;
import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.GlobalExceptionHandler;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(value = ExportController.class, properties = "app.jwt-secret=0123456789abcdef0123456789abcdef")
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, JsonConfig.class, AccessTokenIssuer.class
})
class ExportControllerTest {

    private static final String EXPORTS = "/api/v1/products/exports";
    private static final UUID JOB = UUID.fromString("2b6f9d03-4e1a-4c87-b5d2-8a3e7f1c0d96");
    private static final UUID CATEGORY = UUID.fromString("5a1c7e92-0b3d-4f6a-8e21-9c4d7b3a6f10");
    private static final Instant T = Instant.parse("2026-12-21T15:04:05Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessTokenIssuer issuer;

    @MockitoBean
    ExportService service;

    private User user(Role role) {
        return new User("a@example.com", "A", "hash", role, T);
    }

    private String bearer(User user) {
        return "Bearer " + issuer.issue(user);
    }

    private static JobView pending() {
        return new JobView(JOB, "products_export", JobStatus.PENDING, T, null, null, null, null);
    }

    // -- createProductExport ------------------------------------------------------------------------------------

    @Test
    void creatingAnExportAnswers202WithTheJobAndItsLocation() throws Exception {
        User caller = user(Role.USER);
        when(service.create(eq(caller.getId()), any())).thenReturn(pending());

        mvc.perform(post(EXPORTS)
                        .header("Authorization", bearer(caller))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category_id\":\"" + CATEGORY + "\",\"active\":true}"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "/api/v1/jobs/" + JOB))
                .andExpect(jsonPath("$.id").value(JOB.toString()))
                .andExpect(jsonPath("$.type").value("products_export"))
                .andExpect(jsonPath("$.status").value("pending"))
                .andExpect(jsonPath("$.created_at").value("2026-12-21T15:04:05Z"))
                .andExpect(jsonPath("$.started_at").value((Object) null))
                .andExpect(jsonPath("$.finished_at").value((Object) null))
                .andExpect(jsonPath("$.error").value((Object) null))
                .andExpect(jsonPath("$.result_url").value((Object) null));

        ArgumentCaptor<ExportRequest> filters = ArgumentCaptor.forClass(ExportRequest.class);
        verify(service).create(eq(caller.getId()), filters.capture());
        assertThat(filters.getValue()).isEqualTo(new ExportRequest(CATEGORY, true));
    }

    @Test
    void anAbsentOrEmptyBodyIsAnExportWithoutFilters() throws Exception {
        User caller = user(Role.USER);
        when(service.create(eq(caller.getId()), any())).thenReturn(pending());

        mvc.perform(post(EXPORTS).header("Authorization", bearer(caller))).andExpect(status().isAccepted());
        mvc.perform(post(EXPORTS)
                        .header("Authorization", bearer(caller))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isAccepted());
    }

    @Test
    void invalidFiltersAre422AndUnknownFieldsToo() throws Exception {
        String auth = bearer(user(Role.USER));
        mvc.perform(post(EXPORTS)
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category_id\":\"nope\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("category_id"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
        mvc.perform(post(EXPORTS)
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":\"yes\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("active"));
        mvc.perform(post(EXPORTS)
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"format\":\"xml\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].code").value("unknown_field"));
        mvc.perform(post(EXPORTS)
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void withoutATokenEveryRouteIs401() throws Exception {
        mvc.perform(post(EXPORTS)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/jobs/" + JOB)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/jobs/" + JOB + "/result")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    // -- getJob -------------------------------------------------------------------------------------------------

    @Test
    void theOwnerReadsTheJobAsANonAdmin() throws Exception {
        User caller = user(Role.USER);
        when(service.get(JOB, caller.getId(), false))
                .thenReturn(new JobView(
                        JOB, "products_export", JobStatus.SUCCEEDED, T, T, T, null, "/api/v1/jobs/" + JOB + "/result"));

        mvc.perform(get("/api/v1/jobs/" + JOB).header("Authorization", bearer(caller)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("succeeded"))
                .andExpect(jsonPath("$.result_url").value("/api/v1/jobs/" + JOB + "/result"));
    }

    @Test
    void anAdminReadsAnyJobWithTheAdminFlag() throws Exception {
        User admin = user(Role.ADMIN);
        when(service.get(JOB, admin.getId(), true)).thenReturn(pending());

        mvc.perform(get("/api/v1/jobs/" + JOB).header("Authorization", bearer(admin)))
                .andExpect(status().isOk());
        verify(service).get(JOB, admin.getId(), true);
    }

    @Test
    void aJobOfSomeoneElseIsA404() throws Exception {
        User other = user(Role.USER);
        when(service.get(JOB, other.getId(), false)).thenThrow(ApiException.notFound("The job was not found."));

        mvc.perform(get("/api/v1/jobs/" + JOB).header("Authorization", bearer(other)))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", "application/problem+json"));
    }

    @Test
    void anIdThatIsNotAUuidIsA404() throws Exception {
        String auth = bearer(user(Role.USER));
        mvc.perform(get("/api/v1/jobs/not-a-uuid").header("Authorization", auth))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/jobs/not-a-uuid/result").header("Authorization", auth))
                .andExpect(status().isNotFound());
        verifyNoInteractions(service);
    }

    // -- getJobResult -------------------------------------------------------------------------------------------

    @Test
    void theResultIs409UntilTheJobSucceeded() throws Exception {
        User caller = user(Role.USER);
        when(service.result(JOB, caller.getId(), false)).thenThrow(ApiException.conflict("The job has no result yet."));

        mvc.perform(get("/api/v1/jobs/" + JOB + "/result").header("Authorization", bearer(caller)))
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Type", "application/problem+json"));
    }

    @Test
    void aSucceededResultIsTheCsvAsAnAttachment() throws Exception {
        User caller = user(Role.USER);
        String csv = ProductCsv.HEADER + "\r\n";
        when(service.result(JOB, caller.getId(), false)).thenReturn(csv);

        MvcResult result = mvc.perform(get("/api/v1/jobs/" + JOB + "/result").header("Authorization", bearer(caller)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"products-" + JOB + ".csv\""))
                .andReturn();
        assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(csv.getBytes("UTF-8"));
    }

    @Test
    void theResultOfSomeoneElsesJobIsA404() throws Exception {
        User other = user(Role.USER);
        when(service.result(JOB, other.getId(), false)).thenThrow(ApiException.notFound("The job was not found."));

        mvc.perform(get("/api/v1/jobs/" + JOB + "/result").header("Authorization", bearer(other)))
                .andExpect(status().isNotFound());
    }
}
