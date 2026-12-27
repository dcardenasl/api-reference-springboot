package com.dcardenasl.apireference.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import com.dcardenasl.apireference.common.web.ListQuery;
import java.time.Instant;
import java.util.List;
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

@WebMvcTest(value = UserController.class, properties = "app.jwt-secret=0123456789abcdef0123456789abcdef")
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, JsonConfig.class, AccessTokenIssuer.class
})
class UserControllerTest {

    private static final String USERS = "/api/v1/users";
    private static final UUID ID = UUID.fromString("3f2b8c1e-6a4d-4e2b-9c1a-7d5e0f8a1b2c");
    private static final Instant T = Instant.parse("2026-12-21T15:04:05Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessTokenIssuer issuer;

    @MockitoBean
    UserService service;

    private final User adminUser = new User("admin@example.com", "Admin", "hash", Role.ADMIN, T);
    private final User regularUser = new User("ana@example.com", "Ana", "hash", Role.USER, T);

    private String bearer(User user) {
        return "Bearer " + issuer.issue(user);
    }

    private MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", bearer(adminUser)).contentType("application/json");
    }

    private MockHttpServletRequestBuilder asUser(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", bearer(regularUser)).contentType("application/json");
    }

    private static UserView view() {
        return new UserView(ID, "ana@example.com", "Ana Pérez", "user", true, T, T);
    }

    // -- access ---------------------------------------------------------------------------------------------

    @Test
    void withoutATokenEveryRouteIs401() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                get(USERS),
                post(USERS).contentType("application/json").content("{}"),
                get(USERS + "/" + ID),
                patch(USERS + "/" + ID).contentType("application/json").content("{}"),
                delete(USERS + "/" + ID),
                get(USERS + "/me"),
                patch(USERS + "/me").contentType("application/json").content("{}"))) {
            mvc.perform(request).andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(service);
    }

    @Test
    void aRegularUserGets403OnEveryAdminRoute() throws Exception {
        String body = "{\"name\":\"X\"}";
        for (MockHttpServletRequestBuilder request : List.of(
                get(USERS),
                post(USERS)
                        .content(
                                "{\"email\":\"b@example.com\",\"name\":\"B\",\"password\":\"another-long-passphrase\"}"),
                get(USERS + "/" + ID),
                patch(USERS + "/" + ID).content(body),
                delete(USERS + "/" + ID))) {
            mvc.perform(asUser(request))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.type").value("urn:api-reference:problem:forbidden"));
        }
        verifyNoInteractions(service);
    }

    // -- /users/me ------------------------------------------------------------------------------------------

    @Test
    void anyUserReadsTheirOwnProfileAndMeBeatsTheIdRoute() throws Exception {
        when(service.me(regularUser.getId())).thenReturn(view());
        mvc.perform(asUser(get(USERS + "/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.role").value("user"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.created_at").value("2026-12-21T15:04:05Z"))
                .andExpect(jsonPath("$.updated_at").value("2026-12-21T15:04:05Z"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.password_hash").doesNotExist());
    }

    @Test
    void aUserUpdatesTheirNameAndPassword() throws Exception {
        when(service.updateMe(eq(regularUser.getId()), any(UserRequests.SelfUpdate.class)))
                .thenReturn(view());
        mvc.perform(asUser(patch(USERS + "/me")
                        .content("{\"name\":\"  Ana Pérez \",\"current_password\":\"old-password-123\","
                                + "\"new_password\":\"another-long-passphrase\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana Pérez"));
        ArgumentCaptor<UserRequests.SelfUpdate> sent = ArgumentCaptor.forClass(UserRequests.SelfUpdate.class);
        verify(service).updateMe(eq(regularUser.getId()), sent.capture());
        assertThat(sent.getValue())
                .isEqualTo(new UserRequests.SelfUpdate("Ana Pérez", "old-password-123", "another-long-passphrase"));
    }

    @Test
    void roleEmailAndActiveAreUnknownFieldsOnMe() throws Exception {
        for (String field : List.of("role", "email", "active")) {
            String value = field.equals("active") ? "false" : "\"admin\"";
            mvc.perform(asUser(patch(USERS + "/me").content("{\"" + field + "\":" + value + "}")))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.type").value("urn:api-reference:problem:validation-error"))
                    .andExpect(jsonPath("$.errors[0].field").value(field))
                    .andExpect(jsonPath("$.errors[0].code").value("unknown_field"));
        }
        verifyNoInteractions(service);
    }

    @Test
    void aWrongCurrentPasswordIs422OnCurrentPassword() throws Exception {
        when(service.updateMe(any(), any(UserRequests.SelfUpdate.class)))
                .thenThrow(ApiException.validation("current_password", "invalid_value"));
        mvc.perform(asUser(patch(USERS + "/me")
                        .content("{\"current_password\":\"wrong\",\"new_password\":\"another-long-passphrase\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("current_password"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_value"));
    }

    @Test
    void anEmptyBodyOnMeIs422OnBody() throws Exception {
        mvc.perform(asUser(patch(USERS + "/me").content("{}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("body"))
                .andExpect(jsonPath("$.errors[0].code").value("required"));
        verifyNoInteractions(service);
    }

    @Test
    void thePasswordPairMustComeTogetherAndNewPasswordMustBeLongEnough() throws Exception {
        mvc.perform(asUser(patch(USERS + "/me").content("{\"new_password\":\"another-long-passphrase\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("current_password"))
                .andExpect(jsonPath("$.errors[0].code").value("required"));
        mvc.perform(asUser(patch(USERS + "/me").content("{\"current_password\":\"old-password-123\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("new_password"))
                .andExpect(jsonPath("$.errors[0].code").value("required"));
        mvc.perform(asUser(patch(USERS + "/me").content("{\"current_password\":\"x\",\"new_password\":\"short\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("new_password"))
                .andExpect(jsonPath("$.errors[0].code").value("too_short"));
        mvc.perform(asUser(patch(USERS + "/me").content("{\"name\":\"\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].code").value("too_short"));
        mvc.perform(asUser(patch(USERS + "/me").content("{\"name\":null}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("body"));
        verifyNoInteractions(service);
    }

    // -- list -----------------------------------------------------------------------------------------------

    @Test
    void anAdminListsUsersWithFiltersSortAndSearch() throws Exception {
        when(service.list(any(ListQuery.class), any(UserFilter.class)))
                .thenReturn(new PageImpl<>(List.of(view()), PageRequest.of(0, 20), 1));
        mvc.perform(asAdmin(get(USERS)
                        .param("role", "user")
                        .param("active", "true")
                        .param("q", "ana")
                        .param("sort", "-email")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].email").value("ana@example.com"))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.links.self")
                        .value(org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("role=user"),
                                org.hamcrest.Matchers.containsString("active=true"),
                                org.hamcrest.Matchers.containsString("q=ana"))));
        ArgumentCaptor<ListQuery> query = ArgumentCaptor.forClass(ListQuery.class);
        verify(service).list(query.capture(), eq(new UserFilter(Role.USER, true)));
        assertThat(query.getValue().sort().get(0)).isEqualTo(new ListQuery.SortOrder("email", true));
        assertThat(query.getValue().q()).isEqualTo("ana");
    }

    @Test
    void theDefaultListSortIsNewestFirst() throws Exception {
        when(service.list(any(ListQuery.class), any(UserFilter.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
        mvc.perform(asAdmin(get(USERS))).andExpect(status().isOk());
        ArgumentCaptor<ListQuery> query = ArgumentCaptor.forClass(ListQuery.class);
        verify(service).list(query.capture(), eq(new UserFilter(null, null)));
        assertThat(query.getValue().sort())
                .containsExactly(new ListQuery.SortOrder("created_at", true), new ListQuery.SortOrder("id", false));
    }

    @Test
    void invalidListParametersAre422() throws Exception {
        mvc.perform(asAdmin(
                        get(USERS).param("role", "root").param("active", "yes").param("sort", "role")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[?(@.field=='sort')].code").value("invalid_value"));
        mvc.perform(asAdmin(get(USERS).param("role", "root").param("active", "yes")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[?(@.field=='role')].code").value("invalid_value"))
                .andExpect(jsonPath("$.errors[?(@.field=='active')].code").value("invalid_format"));
        verifyNoInteractions(service);
    }

    // -- create ---------------------------------------------------------------------------------------------

    @Test
    void createReturns201WithALocationHeader() throws Exception {
        when(service.create(eq(adminUser.getId()), any(UserRequests.Create.class)))
                .thenReturn(view());
        mvc.perform(asAdmin(post(USERS)
                        .content("{\"email\":\"ana@example.com\",\"name\":\"Ana Pérez\","
                                + "\"password\":\"correct-horse-battery\",\"role\":\"user\"}")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/users/" + ID))
                .andExpect(jsonPath("$.id").value(ID.toString()));
        ArgumentCaptor<UserRequests.Create> sent = ArgumentCaptor.forClass(UserRequests.Create.class);
        verify(service).create(eq(adminUser.getId()), sent.capture());
        assertThat(sent.getValue().role()).isEqualTo(Role.USER);
    }

    @Test
    void createValidatesEveryField() throws Exception {
        mvc.perform(asAdmin(post(USERS).content("{\"name\":\"   \",\"password\":\"short\",\"role\":\"root\"}")))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(asAdmin(post(USERS).content("{\"name\":\"   \",\"password\":\"short\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[?(@.field=='email')].code").value("required"))
                .andExpect(jsonPath("$.errors[?(@.field=='name')].code").value("required"))
                .andExpect(jsonPath("$.errors[?(@.field=='password')].code").value("too_short"));
        mvc.perform(asAdmin(post(USERS)
                        .content("{\"email\":\"nope\",\"name\":\"A\",\"password\":\"correct-horse-battery\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("email"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
        mvc.perform(asAdmin(post(USERS)
                        .content("{\"email\":\"a@example.com\",\"name\":\"A\","
                                + "\"password\":\"correct-horse-battery\",\"role\":\"root\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("role"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_value"));
        mvc.perform(asAdmin(post(USERS)
                        .content("{\"email\":\"a@example.com\",\"name\":\"" + "n".repeat(101)
                                + "\",\"password\":\"correct-horse-battery\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].code").value("too_long"));
        verifyNoInteractions(service);
    }

    @Test
    void aTakenEmailIs409() throws Exception {
        when(service.create(any(), any(UserRequests.Create.class)))
                .thenThrow(ApiException.conflict("A user with this email already exists."));
        mvc.perform(
                        asAdmin(
                                post(USERS)
                                        .content(
                                                "{\"email\":\"ana@example.com\",\"name\":\"A\",\"password\":\"correct-horse-battery\"}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:conflict"));
    }

    // -- get / update / delete ------------------------------------------------------------------------------

    @Test
    void getReturnsTheUserAndABadIdIs404() throws Exception {
        when(service.get(ID)).thenReturn(view());
        mvc.perform(asAdmin(get(USERS + "/" + ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana Pérez"));
        mvc.perform(asAdmin(get(USERS + "/not-a-uuid")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:not-found"));
    }

    @Test
    void anUnknownUserIs404() throws Exception {
        when(service.get(any(UUID.class))).thenThrow(ApiException.notFound("User not found."));
        mvc.perform(asAdmin(get(USERS + "/" + UUID.randomUUID()))).andExpect(status().isNotFound());
    }

    @Test
    void updateForwardsTheActorTheIdAndTheFields() throws Exception {
        when(service.update(any(), eq(ID), any(UserRequests.Update.class))).thenReturn(view());
        mvc.perform(asAdmin(patch(USERS + "/" + ID)
                        .content("{\"role\":\"admin\",\"active\":false,\"password\":\"another-long-passphrase\"}")))
                .andExpect(status().isOk());
        ArgumentCaptor<UserRequests.Update> sent = ArgumentCaptor.forClass(UserRequests.Update.class);
        verify(service).update(eq(adminUser.getId()), eq(ID), sent.capture());
        assertThat(sent.getValue())
                .isEqualTo(new UserRequests.Update(null, null, Role.ADMIN, false, "another-long-passphrase"));
    }

    @Test
    void anEmptyOrInvalidUpdateIs422() throws Exception {
        mvc.perform(asAdmin(patch(USERS + "/" + ID).content("{}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("body"))
                .andExpect(jsonPath("$.errors[0].code").value("required"));
        mvc.perform(asAdmin(patch(USERS + "/" + ID).content("{\"role\":\"root\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("role"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_value"));
        mvc.perform(asAdmin(patch(USERS + "/" + ID).content("{\"active\":\"no\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("active"));
        for (String blank : List.of("", " ", "   ")) {
            mvc.perform(asAdmin(patch(USERS + "/" + ID).content("{\"email\":\"" + blank + "\"}")))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.errors[0].field").value("email"))
                    .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));
        }
        mvc.perform(asAdmin(patch(USERS + "/" + ID).content("{\"email\":null}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("body"));
        mvc.perform(asAdmin(patch(USERS + "/" + ID).content("{\"id\":\"" + ID + "\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].code").value("unknown_field"));
        verifyNoInteractions(service);
    }

    @Test
    void selfProtectionConflictsAre409() throws Exception {
        when(service.update(any(), any(), any(UserRequests.Update.class)))
                .thenThrow(ApiException.conflict("An admin cannot demote or deactivate their own account."));
        mvc.perform(asAdmin(patch(USERS + "/" + adminUser.getId()).content("{\"role\":\"user\"}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:conflict"));
        org.mockito.Mockito.doThrow(ApiException.conflict("An admin cannot delete their own account."))
                .when(service)
                .delete(any(), any());
        mvc.perform(asAdmin(delete(USERS + "/" + adminUser.getId()))).andExpect(status().isConflict());
    }

    @Test
    void deleteReturns204AndPassesTheActor() throws Exception {
        mvc.perform(asAdmin(delete(USERS + "/" + ID))).andExpect(status().isNoContent());
        verify(service).delete(adminUser.getId(), ID);
    }
}
