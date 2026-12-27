package com.dcardenasl.apireference.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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

import com.dcardenasl.apireference.audit.AuditEntityType;
import com.dcardenasl.apireference.audit.AuditService;
import com.dcardenasl.apireference.auth.AccessTokenIssuer;
import com.dcardenasl.apireference.common.JsonConfig;
import com.dcardenasl.apireference.common.JwtConfig;
import com.dcardenasl.apireference.common.SecurityConfig;
import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.GlobalExceptionHandler;
import com.dcardenasl.apireference.common.web.ListQuery;
import com.dcardenasl.apireference.common.web.Patch;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@WebMvcTest(value = CategoryController.class, properties = "app.jwt-secret=0123456789abcdef0123456789abcdef")
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, JsonConfig.class, AccessTokenIssuer.class
})
class CategoryTest {

    private static final String CATEGORIES = "/api/v1/categories";
    private static final UUID ID = UUID.fromString("5a1c7e92-0b3d-4f6a-8e21-9c4d7b3a6f10");
    private static final Instant CREATED = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-21T15:04:05Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessTokenIssuer issuer;

    @MockitoBean
    CategoryService service;

    private final User regularUser = new User("ana@example.com", "Ana", "hash", Role.USER, CREATED);

    private MockHttpServletRequestBuilder asUser(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + issuer.issue(regularUser))
                .contentType("application/json");
    }

    private static CategoryView view() {
        return new CategoryView(ID, "Keyboards", null, CREATED, NOW);
    }

    // -- HTTP -----------------------------------------------------------------------------------------------

    @Test
    void withoutATokenEveryRouteIs401() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                get(CATEGORIES),
                post(CATEGORIES).contentType("application/json").content("{}"),
                get(CATEGORIES + "/" + ID),
                patch(CATEGORIES + "/" + ID).contentType("application/json").content("{}"),
                delete(CATEGORIES + "/" + ID))) {
            mvc.perform(request).andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(service);
    }

    @Test
    void aRegularUserCreatesAndGets201WithLocation() throws Exception {
        when(service.create(eq(regularUser.getId()), any(CategoryRequests.Create.class)))
                .thenReturn(view());
        mvc.perform(asUser(post(CATEGORIES).content("{\"name\":\"  Keyboards \"}")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", CATEGORIES + "/" + ID))
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.name").value("Keyboards"))
                .andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.created_at").value("2026-12-01T10:00:00Z"))
                .andExpect(jsonPath("$.updated_at").value("2026-12-21T15:04:05Z"));
        ArgumentCaptor<CategoryRequests.Create> sent = ArgumentCaptor.forClass(CategoryRequests.Create.class);
        verify(service).create(eq(regularUser.getId()), sent.capture());
        assertThat(sent.getValue()).isEqualTo(new CategoryRequests.Create("Keyboards", null));
    }

    @Test
    void descriptionIsStoredAsSentOnCreateAndUpdate() {
        assertThat(new CategoryRequests.Create("A", "  hello \n").description()).isEqualTo("  hello \n");
        assertThat(new CategoryRequests.Update(null, Patch.of("  hi  "))
                        .description()
                        .value())
                .isEqualTo("  hi  ");
        assertThat(new CategoryRequests.Update(null, Patch.ofNull())
                        .description()
                        .isNull())
                .isTrue();
        assertThat(new CategoryRequests.Update("N", null).description()).isNull();
    }

    @Test
    void createValidatesTheBody() throws Exception {
        mvc.perform(asUser(post(CATEGORIES).content("{}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].code").value("required"));
        mvc.perform(asUser(post(CATEGORIES).content("{\"name\":\"" + "x".repeat(81) + "\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].code").value("too_long"));
        mvc.perform(asUser(post(CATEGORIES).content("{\"name\":\"A\",\"description\":\"" + "x".repeat(501) + "\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("description"))
                .andExpect(jsonPath("$.errors[0].code").value("too_long"));
        mvc.perform(asUser(post(CATEGORIES).content("{\"name\":\"A\",\"color\":\"red\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("color"))
                .andExpect(jsonPath("$.errors[0].code").value("unknown_field"));
        mvc.perform(asUser(post(CATEGORIES).content("{\"name\":"))).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void aDuplicateNameIs409() throws Exception {
        when(service.create(any(), any(CategoryRequests.Create.class)))
                .thenThrow(ApiException.conflict("A category with this name already exists."));
        mvc.perform(asUser(post(CATEGORIES).content("{\"name\":\"Keyboards\"}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:conflict"));
    }

    @Test
    void getReturnsTheCategoryAndAMissingOrMalformedIdIs404() throws Exception {
        when(service.get(ID)).thenReturn(view());
        mvc.perform(asUser(get(CATEGORIES + "/" + ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Keyboards"));
        UUID missing = UUID.randomUUID();
        when(service.get(missing)).thenThrow(ApiException.notFound("Category not found."));
        mvc.perform(asUser(get(CATEGORIES + "/" + missing))).andExpect(status().isNotFound());
        mvc.perform(asUser(get(CATEGORIES + "/not-a-uuid"))).andExpect(status().isNotFound());
    }

    @Test
    void listWrapsThePageAndPassesSortAndSearch() throws Exception {
        when(service.list(any(ListQuery.class))).thenReturn(new PageImpl<>(List.of(view()), PageRequest.of(0, 20), 1));
        mvc.perform(asUser(get(CATEGORIES).param("q", "key").param("sort", "-created_at")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Keyboards"))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.links.self").value(CATEGORIES + "?page=1&per_page=20&sort=-created_at&q=key"));
        ArgumentCaptor<ListQuery> query = ArgumentCaptor.forClass(ListQuery.class);
        verify(service).list(query.capture());
        assertThat(query.getValue().q()).isEqualTo("key");
        assertThat(query.getValue().sort().get(0)).isEqualTo(new ListQuery.SortOrder("created_at", true));
    }

    @Test
    void theDefaultSortIsNameAndOtherSortsAre422() throws Exception {
        when(service.list(any(ListQuery.class))).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
        mvc.perform(asUser(get(CATEGORIES))).andExpect(status().isOk());
        ArgumentCaptor<ListQuery> query = ArgumentCaptor.forClass(ListQuery.class);
        verify(service).list(query.capture());
        assertThat(query.getValue().sort().get(0)).isEqualTo(new ListQuery.SortOrder("name", false));
        mvc.perform(asUser(get(CATEGORIES).param("sort", "description")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("sort"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_value"));
    }

    @Test
    void patchPassesTheFieldsAndDistinguishesNullFromAbsent() throws Exception {
        when(service.update(eq(regularUser.getId()), eq(ID), any(CategoryRequests.Update.class)))
                .thenReturn(view());
        mvc.perform(asUser(patch(CATEGORIES + "/" + ID).content("{\"description\":null}")))
                .andExpect(status().isOk());
        ArgumentCaptor<CategoryRequests.Update> sent = ArgumentCaptor.forClass(CategoryRequests.Update.class);
        verify(service).update(eq(regularUser.getId()), eq(ID), sent.capture());
        assertThat(sent.getValue().name()).isNull();
        assertThat(sent.getValue().description().isNull()).isTrue();
    }

    @Test
    void patchValidation() throws Exception {
        mvc.perform(asUser(patch(CATEGORIES + "/" + ID).content("{}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("body"))
                .andExpect(jsonPath("$.errors[0].code").value("required"));
        mvc.perform(asUser(patch(CATEGORIES + "/" + ID).content("{\"name\":\"\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].code").value("too_short"));
        mvc.perform(asUser(patch(CATEGORIES + "/" + ID).content("{\"description\":\"" + "x".repeat(501) + "\"}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("description"))
                .andExpect(jsonPath("$.errors[0].code").value("too_long"));
        verifyNoInteractions(service);
    }

    @Test
    void deleteIs204AndADeleteWithProductsIs409() throws Exception {
        mvc.perform(asUser(delete(CATEGORIES + "/" + ID))).andExpect(status().isNoContent());
        verify(service).delete(regularUser.getId(), ID);
        UUID busy = UUID.randomUUID();
        org.mockito.Mockito.doThrow(ApiException.conflict("The category still has products."))
                .when(service)
                .delete(any(), eq(busy));
        mvc.perform(asUser(delete(CATEGORIES + "/" + busy)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:conflict"));
    }

    // -- service --------------------------------------------------------------------------------------------

    @Nested
    class ServiceRules {

        private final UUID actor = UUID.randomUUID();
        private CategoryRepository categories;
        private AuditService audit;
        private CategoryService rules;
        private Category keyboards;

        @BeforeEach
        void setUp() {
            categories = mock(CategoryRepository.class);
            audit = mock(AuditService.class);
            rules = new CategoryService(categories, audit, Clock.fixed(NOW, ZoneOffset.UTC));
            keyboards = new Category("Keyboards", "Mechanical", CREATED);
            when(categories.findById(keyboards.getId())).thenReturn(Optional.of(keyboards));
            when(categories.findByNameIgnoreCase(any())).thenReturn(Optional.empty());
            when(categories.saveAndFlush(any(Category.class))).thenAnswer(call -> call.getArgument(0));
        }

        @SuppressWarnings("unchecked")
        private Map<String, Object> captured(ArgumentCaptor<Map<String, ?>> captor) {
            return (Map<String, Object>) captor.getValue();
        }

        private void assertConflict(Runnable call) {
            assertThatThrownBy(call::run)
                    .isInstanceOfSatisfying(
                            ApiException.class,
                            e -> assertThat(e.status().value()).isEqualTo(409));
        }

        @Test
        void everyWriteRunsInATransactionSoItsAuditEntryJoinsIt() {
            for (Method method : CategoryService.class.getDeclaredMethods()) {
                if (java.lang.reflect.Modifier.isPublic(method.getModifiers())
                        && Set.of("create", "update", "delete").contains(method.getName())) {
                    Transactional tx = method.getAnnotation(Transactional.class);
                    assertThat(tx).as(method.getName()).isNotNull();
                    assertThat(tx.readOnly()).isFalse();
                }
            }
        }

        @Test
        void createStoresAndAuditsTheCategory() {
            CategoryView created = rules.create(actor, new CategoryRequests.Create("Mice", null));
            assertThat(created.name()).isEqualTo("Mice");
            assertThat(created.description()).isNull();
            assertThat(created.createdAt()).isEqualTo(NOW);
            ArgumentCaptor<Map<String, ?>> fields = ArgumentCaptor.forClass(Map.class);
            verify(audit).recordCreate(eq(actor), eq(AuditEntityType.CATEGORY), eq(created.id()), fields.capture());
            assertThat(captured(fields))
                    .containsEntry("name", "Mice")
                    .containsEntry("description", null)
                    .containsEntry("id", created.id().toString());
        }

        @Test
        void createWithATakenNameIsA409WithoutAuditEntry() {
            when(categories.findByNameIgnoreCase("KEYBOARDS")).thenReturn(Optional.of(keyboards));
            assertConflict(() -> rules.create(actor, new CategoryRequests.Create("KEYBOARDS", null)));
            verify(categories, never()).saveAndFlush(any());
            verifyNoInteractions(audit);
        }

        @Test
        void aRaceOnTheUniqueIndexIsAlsoA409() {
            when(categories.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));
            assertConflict(() -> rules.create(actor, new CategoryRequests.Create("Mice", null)));
            verifyNoInteractions(audit);
        }

        @Test
        void updateChangesNameAndAuditsOnlyWhatChanged() {
            CategoryView view =
                    rules.update(actor, keyboards.getId(), new CategoryRequests.Update("Input devices", null));
            assertThat(view.name()).isEqualTo("Input devices");
            assertThat(view.description()).isEqualTo("Mechanical");
            assertThat(view.createdAt()).isEqualTo(CREATED);
            assertThat(view.updatedAt()).isEqualTo(NOW);
            ArgumentCaptor<Map<String, ?>> before = ArgumentCaptor.forClass(Map.class);
            ArgumentCaptor<Map<String, ?>> after = ArgumentCaptor.forClass(Map.class);
            verify(audit)
                    .recordUpdate(
                            eq(actor),
                            eq(AuditEntityType.CATEGORY),
                            eq(keyboards.getId()),
                            before.capture(),
                            after.capture());
            assertThat(captured(before)).containsEntry("name", "Keyboards");
            assertThat(captured(after)).containsEntry("name", "Input devices");
        }

        @Test
        void aNullDescriptionClearsItAndAnAbsentOneKeepsIt() {
            CategoryView cleared =
                    rules.update(actor, keyboards.getId(), new CategoryRequests.Update(null, Patch.ofNull()));
            assertThat(cleared.description()).isNull();
            assertThat(cleared.name()).isEqualTo("Keyboards");
        }

        @Test
        void renamingToItsOwnNameInAnotherCaseIsAllowedAndToAnotherCategoryIs409() {
            when(categories.findByNameIgnoreCase("KEYBOARDS")).thenReturn(Optional.of(keyboards));
            assertThat(rules.update(actor, keyboards.getId(), new CategoryRequests.Update("KEYBOARDS", null))
                            .name())
                    .isEqualTo("KEYBOARDS");
            Category other = new Category("Mice", null, CREATED);
            when(categories.findByNameIgnoreCase("Mice")).thenReturn(Optional.of(other));
            assertConflict(() -> rules.update(actor, keyboards.getId(), new CategoryRequests.Update("Mice", null)));
        }

        @Test
        void updateOrDeleteOfAMissingCategoryIs404() {
            UUID missing = UUID.randomUUID();
            when(categories.findById(missing)).thenReturn(Optional.empty());
            for (Runnable call : List.<Runnable>of(
                    () -> rules.get(missing),
                    () -> rules.update(actor, missing, new CategoryRequests.Update("X", null)),
                    () -> rules.delete(actor, missing))) {
                assertThatThrownBy(call::run)
                        .isInstanceOfSatisfying(
                                ApiException.class,
                                e -> assertThat(e.status().value()).isEqualTo(404));
            }
            verifyNoInteractions(audit);
        }

        @Test
        void deleteRemovesAndAuditsTheCategoryWithItsFields() {
            rules.delete(actor, keyboards.getId());
            verify(categories).delete(keyboards);
            ArgumentCaptor<Map<String, ?>> fields = ArgumentCaptor.forClass(Map.class);
            verify(audit)
                    .recordDelete(eq(actor), eq(AuditEntityType.CATEGORY), eq(keyboards.getId()), fields.capture());
            assertThat(captured(fields)).containsEntry("name", "Keyboards").containsEntry("description", "Mechanical");
        }

        @Test
        void deleteWithProductsIs409AndDeletesNothing() {
            when(categories.hasProducts(keyboards.getId())).thenReturn(true);
            assertConflict(() -> rules.delete(actor, keyboards.getId()));
            verify(categories, never()).delete(any(Category.class));
            verifyNoInteractions(audit);
        }

        @Test
        void aProductAddedDuringTheDeleteIsAlsoA409() {
            org.mockito.Mockito.doThrow(new DataIntegrityViolationException("fk"))
                    .when(categories)
                    .flush();
            assertConflict(() -> rules.delete(actor, keyboards.getId()));
            verifyNoInteractions(audit);
        }
    }
}
