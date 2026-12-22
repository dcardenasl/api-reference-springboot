package com.dcardenasl.apireference.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dcardenasl.apireference.auth.AccessTokenIssuer;
import com.dcardenasl.apireference.common.JsonConfig;
import com.dcardenasl.apireference.common.JwtConfig;
import com.dcardenasl.apireference.common.SecurityConfig;
import com.dcardenasl.apireference.common.error.GlobalExceptionHandler;
import com.dcardenasl.apireference.common.web.ListQuery;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(value = AuditController.class, properties = "app.jwt-secret=0123456789abcdef0123456789abcdef")
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, JsonConfig.class, AccessTokenIssuer.class
})
class AuditControllerTest {

    private static final String LIST = "/api/v1/audit-entries";
    private static final UUID ID = UUID.fromString("7c0e2a64-81b5-4d39-a2f6-5b9d3e1c8f07");
    private static final UUID ACTOR = UUID.fromString("3f2b8c1e-6a4d-4e2b-9c1a-7d5e0f8a1b2c");
    private static final UUID ENTITY = UUID.fromString("9d3e4b71-2c58-4a0f-b6e3-1f7a8c5d2e44");

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessTokenIssuer issuer;

    @MockitoBean
    AuditService service;

    private String token(Role role) {
        return "Bearer " + issuer.issue(new User("a@example.com", "A", "hash", role, Instant.now()));
    }

    private MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", token(Role.ADMIN));
    }

    private static AuditEntryView entry() {
        return new AuditEntryView(
                ID,
                Instant.parse("2026-12-21T15:04:05Z"),
                ACTOR,
                "update",
                "product",
                ENTITY,
                new AuditEntryView.Changes(Map.of("price_cents", 8990), Map.of("price_cents", 7990)));
    }

    private void listReturns(List<AuditEntryView> rows, long total) {
        when(service.list(any(ListQuery.class), any(AuditFilter.class)))
                .thenReturn(new PageImpl<>(rows, PageRequest.of(0, 20), total));
    }

    // -- access -------------------------------------------------------------------------------------------------

    @Test
    void withoutATokenBothRoutesAre401() throws Exception {
        mvc.perform(get(LIST)).andExpect(status().isUnauthorized());
        mvc.perform(get(LIST + "/" + ID)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void aRegularUserGets403OnBothRoutes() throws Exception {
        mvc.perform(get(LIST).header("Authorization", token(Role.USER)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:forbidden"));
        mvc.perform(get(LIST + "/" + ID).header("Authorization", token(Role.USER)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void thereAreNoWriteRoutes() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                post(LIST), put(LIST + "/" + ID), patch(LIST + "/" + ID), delete(LIST + "/" + ID), delete(LIST))) {
            int code = mvc.perform(
                            asAdmin(request).contentType("application/json").content("{}"))
                    .andReturn()
                    .getResponse()
                    .getStatus();
            assertThat(code).isIn(404, 405);
        }
        verifyNoInteractions(service);
    }

    // -- list ---------------------------------------------------------------------------------------------------

    @Test
    void anAdminListsEntriesInTheAnnexShape() throws Exception {
        listReturns(List.of(entry()), 1);
        mvc.perform(asAdmin(get(LIST)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.data[0].occurred_at").value("2026-12-21T15:04:05Z"))
                .andExpect(jsonPath("$.data[0].actor_id").value(ACTOR.toString()))
                .andExpect(jsonPath("$.data[0].action").value("update"))
                .andExpect(jsonPath("$.data[0].entity_type").value("product"))
                .andExpect(jsonPath("$.data[0].entity_id").value(ENTITY.toString()))
                .andExpect(jsonPath("$.data[0].changes.before.price_cents").value(8990))
                .andExpect(jsonPath("$.data[0].changes.after.price_cents").value(7990))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.meta.total_pages").value(1))
                .andExpect(jsonPath("$.links.prev").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(header().string("Content-Type", "application/json"));
    }

    @Test
    void aCreateHasANullBeforeAndANullActorIsKept() throws Exception {
        AuditEntryView create = new AuditEntryView(
                ID,
                Instant.parse("2026-12-21T15:04:05Z"),
                null,
                "create",
                "user",
                ENTITY,
                new AuditEntryView.Changes(null, Map.of("email", "a@example.com")));
        listReturns(List.of(create), 1);
        String body = mvc.perform(asAdmin(get(LIST)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(body).contains("\"actor_id\":null").contains("\"before\":null");
    }

    @Test
    void theDefaultSortIsNewestFirstWithAnIdTiebreak() throws Exception {
        listReturns(List.of(), 0);
        mvc.perform(asAdmin(get(LIST))).andExpect(status().isOk());
        ArgumentCaptor<ListQuery> query = ArgumentCaptor.forClass(ListQuery.class);
        verify(service).list(query.capture(), any(AuditFilter.class));
        assertThat(query.getValue().sort())
                .containsExactly(new ListQuery.SortOrder("occurred_at", true), new ListQuery.SortOrder("id", false));
    }

    @Test
    void ascendingSortAndAllFiltersReachTheService() throws Exception {
        listReturns(List.of(), 0);
        mvc.perform(asAdmin(get(LIST)
                        .param("sort", "occurred_at")
                        .param("entity_type", "product")
                        .param("entity_id", ENTITY.toString())
                        .param("actor_id", ACTOR.toString())
                        .param("action", "update")
                        .param("from", "2026-12-01T00:00:00Z")
                        .param("to", "2026-12-31T23:59:59.500Z")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.links.self").value(org.hamcrest.Matchers.containsString("entity_type=product")));
        ArgumentCaptor<ListQuery> query = ArgumentCaptor.forClass(ListQuery.class);
        ArgumentCaptor<AuditFilter> filter = ArgumentCaptor.forClass(AuditFilter.class);
        verify(service).list(query.capture(), filter.capture());
        assertThat(query.getValue().sort().get(0)).isEqualTo(new ListQuery.SortOrder("occurred_at", false));
        assertThat(filter.getValue())
                .isEqualTo(new AuditFilter(
                        AuditEntityType.PRODUCT,
                        ENTITY,
                        ACTOR,
                        AuditAction.UPDATE,
                        Instant.parse("2026-12-01T00:00:00Z"),
                        Instant.parse("2026-12-31T23:59:59.500Z")));
    }

    @Test
    void invalidFiltersAre422WithFieldAndCode() throws Exception {
        mvc.perform(asAdmin(get(LIST)
                        .param("entity_type", "order")
                        .param("action", "read")
                        .param("entity_id", "nope")
                        .param("actor_id", "nope")
                        .param("from", "yesterday")
                        .param("to", "2026-12-01")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:validation-error"))
                .andExpect(jsonPath("$.errors[?(@.field=='entity_type')].code").value("invalid_value"))
                .andExpect(jsonPath("$.errors[?(@.field=='action')].code").value("invalid_value"))
                .andExpect(jsonPath("$.errors[?(@.field=='entity_id')].code").value("invalid_format"))
                .andExpect(jsonPath("$.errors[?(@.field=='actor_id')].code").value("invalid_format"))
                .andExpect(jsonPath("$.errors[?(@.field=='from')].code").value("invalid_format"))
                .andExpect(jsonPath("$.errors[?(@.field=='to')].code").value("invalid_format"));
        verifyNoInteractions(service);
    }

    @Test
    void aSortOutsideTheAllowedValuesIs422() throws Exception {
        mvc.perform(asAdmin(get(LIST).param("sort", "action")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("sort"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_value"));
        mvc.perform(asAdmin(get(LIST).param("per_page", "101")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("per_page"))
                .andExpect(jsonPath("$.errors[0].code").value("out_of_range"));
        verifyNoInteractions(service);
    }

    // -- get ----------------------------------------------------------------------------------------------------

    @Test
    void anAdminReadsOneEntry() throws Exception {
        when(service.find(ID)).thenReturn(Optional.of(entry()));
        mvc.perform(asAdmin(get(LIST + "/" + ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.entity_type").value("product"))
                .andExpect(jsonPath("$.changes.after.price_cents").value(7990));
    }

    @Test
    void anUnknownOrMalformedIdIs404() throws Exception {
        when(service.find(any(UUID.class))).thenReturn(Optional.empty());
        mvc.perform(asAdmin(get(LIST + "/" + UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:not-found"));
        mvc.perform(asAdmin(get(LIST + "/not-a-uuid")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:not-found"));
    }
}
