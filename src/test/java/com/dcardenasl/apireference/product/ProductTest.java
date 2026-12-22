package com.dcardenasl.apireference.product;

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
import com.dcardenasl.apireference.category.CategoryRepository;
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

@WebMvcTest(value = ProductController.class, properties = "app.jwt-secret=0123456789abcdef0123456789abcdef")
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, JsonConfig.class, AccessTokenIssuer.class
})
class ProductTest {

    private static final String PRODUCTS = "/api/v1/products";
    private static final UUID ID = UUID.fromString("8d3e1f2a-6b4c-4a7d-9e0f-1a2b3c4d5e6f");
    private static final UUID CATEGORY = UUID.fromString("5a1c7e92-0b3d-4f6a-8e21-9c4d7b3a6f10");
    private static final Instant CREATED = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-21T15:04:05Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessTokenIssuer issuer;

    @MockitoBean
    ProductService service;

    private final User regularUser = new User("ana@example.com", "Ana", "hash", Role.USER, CREATED);

    private MockHttpServletRequestBuilder asUser(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + issuer.issue(regularUser))
                .contentType("application/json");
    }

    private static ProductView view() {
        return new ProductView(ID, "KB-001", "Keyboard", null, 4999, CATEGORY, 0, true, CREATED, NOW);
    }

    private static String body(String extra) {
        return "{\"sku\":\"KB-001\",\"name\":\"Keyboard\",\"price_cents\":4999,\"category_id\":\"" + CATEGORY + "\""
                + extra + "}";
    }

    private void assertCreateIs422(String json, String field, String code) throws Exception {
        mvc.perform(asUser(post(PRODUCTS).content(json)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value(field))
                .andExpect(jsonPath("$.errors[0].code").value(code));
    }

    // -- HTTP -----------------------------------------------------------------------------------------------

    @Test
    void withoutATokenEveryRouteIs401() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                get(PRODUCTS),
                post(PRODUCTS).contentType("application/json").content("{}"),
                get(PRODUCTS + "/" + ID),
                patch(PRODUCTS + "/" + ID).contentType("application/json").content("{}"),
                delete(PRODUCTS + "/" + ID))) {
            mvc.perform(request).andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(service);
    }

    @Test
    void aRegularUserCreatesAndGets201WithLocationAndDefaults() throws Exception {
        when(service.create(eq(regularUser.getId()), any(ProductRequests.Create.class)))
                .thenReturn(view());
        mvc.perform(asUser(post(PRODUCTS).content(body(""))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", PRODUCTS + "/" + ID))
                .andExpect(jsonPath("$.sku").value("KB-001"))
                .andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.price_cents").value(4999))
                .andExpect(jsonPath("$.category_id").value(CATEGORY.toString()))
                .andExpect(jsonPath("$.stock").value(0))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.created_at").value("2026-12-01T10:00:00Z"));
        ArgumentCaptor<ProductRequests.Create> sent = ArgumentCaptor.forClass(ProductRequests.Create.class);
        verify(service).create(eq(regularUser.getId()), sent.capture());
        assertThat(sent.getValue().stockOrDefault()).isZero();
        assertThat(sent.getValue().activeOrDefault()).isTrue();
    }

    @Test
    void createValidatesEveryInputFieldWithTheAnnexCodes() throws Exception {
        mvc.perform(asUser(post(PRODUCTS).content("{}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[?(@.field=='sku')].code").value("required"))
                .andExpect(jsonPath("$.errors[?(@.field=='name')].code").value("required"))
                .andExpect(jsonPath("$.errors[?(@.field=='price_cents')].code").value("required"))
                .andExpect(jsonPath("$.errors[?(@.field=='category_id')].code").value("required"));
        assertCreateIs422(body("").replace("KB-001", "KB"), "sku", "too_short");
        assertCreateIs422(body("").replace("KB-001", "x".repeat(41)), "sku", "too_long");
        assertCreateIs422(body("").replace("KB-001", "KB 001"), "sku", "invalid_format");
        assertCreateIs422(body("").replace("\"Keyboard\"", "\"" + "n".repeat(121) + "\""), "name", "too_long");
        assertCreateIs422(body(",\"description\":\"" + "d".repeat(2001) + "\""), "description", "too_long");
        assertCreateIs422(body("").replace("4999", "-1"), "price_cents", "out_of_range");
        assertCreateIs422(body("").replace("4999", "100000001"), "price_cents", "out_of_range");
        assertCreateIs422(body("").replace("4999", "49.99"), "price_cents", "invalid_format");
        assertCreateIs422(body("").replace("4999", "\"4999\""), "price_cents", "invalid_format");
        assertCreateIs422(body("").replace("\"category_id\":\"" + CATEGORY + "\"", "\"x\":1"), "x", "unknown_field");
        assertCreateIs422(body("").replace(CATEGORY.toString(), "nope"), "category_id", "invalid_format");
        assertCreateIs422(body(",\"stock\":-1"), "stock", "out_of_range");
        assertCreateIs422(body(",\"active\":\"yes\""), "active", "invalid_format");
        verifyNoInteractions(service);
    }

    @Test
    void descriptionIsTrimmedOnCreateAndUpdate() {
        ProductRequests.Create created =
                new ProductRequests.Create("KB-001", "K", "  hello \n", 1L, CATEGORY, null, null);
        assertThat(created.description()).isEqualTo("hello");
        ProductRequests.Update updated =
                new ProductRequests.Update(null, null, Patch.of("  hi  "), null, null, null, null);
        assertThat(updated.description().value()).isEqualTo("hi");
        ProductRequests.Update cleared = new ProductRequests.Update(null, null, Patch.ofNull(), null, null, null, null);
        assertThat(cleared.description().isNull()).isTrue();
    }

    @Test
    void aMissingPriceOrCategoryIsRequired() throws Exception {
        assertCreateIs422(
                "{\"sku\":\"KB-001\",\"name\":\"K\",\"category_id\":\"" + CATEGORY + "\"}", "price_cents", "required");
        assertCreateIs422("{\"sku\":\"KB-001\",\"name\":\"K\",\"price_cents\":1}", "category_id", "required");
    }

    @Test
    void duplicateSkuIs409AndUnknownCategoryIs422OnCategoryId() throws Exception {
        when(service.create(any(), any(ProductRequests.Create.class)))
                .thenThrow(ApiException.conflict("A product with this sku already exists."))
                .thenThrow(ApiException.validation("category_id", "unknown_reference"));
        mvc.perform(asUser(post(PRODUCTS).content(body(""))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:conflict"));
        assertCreateIs422(body(""), "category_id", "unknown_reference");
    }

    @Test
    void getReturnsTheProductAndAMissingOrMalformedIdIs404() throws Exception {
        when(service.get(ID)).thenReturn(view());
        mvc.perform(asUser(get(PRODUCTS + "/" + ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Keyboard"));
        UUID missing = UUID.randomUUID();
        when(service.get(missing)).thenThrow(ApiException.notFound("Product not found."));
        mvc.perform(asUser(get(PRODUCTS + "/" + missing))).andExpect(status().isNotFound());
        mvc.perform(asUser(get(PRODUCTS + "/not-a-uuid"))).andExpect(status().isNotFound());
    }

    @Test
    void listPassesFiltersSortAndSearchAndKeepsThemInTheLinks() throws Exception {
        when(service.list(any(ListQuery.class), any(ProductFilter.class)))
                .thenReturn(new PageImpl<>(List.of(view()), PageRequest.of(0, 20), 1));
        mvc.perform(asUser(get(PRODUCTS)
                        .param("q", "key")
                        .param("sort", "price_cents")
                        .param("category_id", CATEGORY.toString())
                        .param("active", "true")
                        .param("min_price_cents", "100")
                        .param("max_price_cents", "9000")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].sku").value("KB-001"))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.links.self")
                        .value(PRODUCTS + "?page=1&per_page=20&sort=price_cents&q=key&category_id=" + CATEGORY
                                + "&active=true&min_price_cents=100&max_price_cents=9000"));
        ArgumentCaptor<ListQuery> query = ArgumentCaptor.forClass(ListQuery.class);
        ArgumentCaptor<ProductFilter> filter = ArgumentCaptor.forClass(ProductFilter.class);
        verify(service).list(query.capture(), filter.capture());
        assertThat(query.getValue().q()).isEqualTo("key");
        assertThat(query.getValue().sort().get(0)).isEqualTo(new ListQuery.SortOrder("price_cents", false));
        assertThat(filter.getValue()).isEqualTo(new ProductFilter(CATEGORY, true, 100L, 9000L));
    }

    @Test
    void theDefaultSortIsNewestFirst() throws Exception {
        when(service.list(any(ListQuery.class), any(ProductFilter.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
        mvc.perform(asUser(get(PRODUCTS))).andExpect(status().isOk());
        ArgumentCaptor<ListQuery> query = ArgumentCaptor.forClass(ListQuery.class);
        ArgumentCaptor<ProductFilter> filter = ArgumentCaptor.forClass(ProductFilter.class);
        verify(service).list(query.capture(), filter.capture());
        assertThat(query.getValue().sort().get(0)).isEqualTo(new ListQuery.SortOrder("created_at", true));
        assertThat(filter.getValue()).isEqualTo(new ProductFilter(null, null, null, null));
    }

    @Test
    void invalidListParametersAre422() throws Exception {
        String[][] cases = {
            {"category_id", "nope", "category_id", "invalid_format"},
            {"active", "maybe", "active", "invalid_format"},
            {"min_price_cents", "1.5", "min_price_cents", "invalid_format"},
            {"max_price_cents", "abc", "max_price_cents", "invalid_format"},
            {"min_price_cents", "-1", "min_price_cents", "out_of_range"},
            {"max_price_cents", "99999999999999999999", "max_price_cents", "out_of_range"},
            {"sort", "stock", "sort", "invalid_value"},
            {"per_page", "101", "per_page", "out_of_range"},
        };
        for (String[] c : cases) {
            mvc.perform(asUser(get(PRODUCTS).param(c[0], c[1])))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.errors[0].field").value(c[2]))
                    .andExpect(jsonPath("$.errors[0].code").value(c[3]));
        }
        verifyNoInteractions(service);
    }

    @Test
    void patchAcceptsAnyInputFieldAndTellsNullDescriptionFromAbsent() throws Exception {
        when(service.update(eq(regularUser.getId()), eq(ID), any(ProductRequests.Update.class)))
                .thenReturn(view());
        mvc.perform(asUser(patch(PRODUCTS + "/" + ID)
                        .content("{\"description\":null,\"price_cents\":0,\"stock\":3,\"active\":false}")))
                .andExpect(status().isOk());
        ArgumentCaptor<ProductRequests.Update> sent = ArgumentCaptor.forClass(ProductRequests.Update.class);
        verify(service).update(eq(regularUser.getId()), eq(ID), sent.capture());
        assertThat(sent.getValue().description().isNull()).isTrue();
        assertThat(sent.getValue().sku()).isNull();
        assertThat(sent.getValue().priceCents()).isZero();
        assertThat(sent.getValue().stock()).isEqualTo(3);
        assertThat(sent.getValue().active()).isFalse();
    }

    @Test
    void patchRejectsAnEmptyBodyBadValuesAndFieldsThatCannotChange() throws Exception {
        String url = PRODUCTS + "/" + ID;
        mvc.perform(asUser(patch(url).content("{}")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("body"))
                .andExpect(jsonPath("$.errors[0].code").value("required"));
        String[][] cases = {
            {"{\"sku\":\"a b c\"}", "sku", "invalid_format"},
            {"{\"name\":\"\"}", "name", "too_short"},
            {"{\"price_cents\":100000001}", "price_cents", "out_of_range"},
            {"{\"stock\":-5}", "stock", "out_of_range"},
            {"{\"category_id\":\"nope\"}", "category_id", "invalid_format"},
            {"{\"description\":\"" + "d".repeat(2001) + "\"}", "description", "too_long"},
            {"{\"id\":\"" + ID + "\"}", "id", "unknown_field"},
            {"{\"created_at\":\"2026-01-01T00:00:00Z\"}", "created_at", "unknown_field"},
            {"{\"updated_at\":\"2026-01-01T00:00:00Z\"}", "updated_at", "unknown_field"},
        };
        for (String[] c : cases) {
            mvc.perform(asUser(patch(url).content(c[0])))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.errors[0].field").value(c[1]))
                    .andExpect(jsonPath("$.errors[0].code").value(c[2]));
        }
        verifyNoInteractions(service);
    }

    @Test
    void deleteIs204AndAMissingProductIs404() throws Exception {
        mvc.perform(asUser(delete(PRODUCTS + "/" + ID))).andExpect(status().isNoContent());
        verify(service).delete(regularUser.getId(), ID);
        UUID missing = UUID.randomUUID();
        org.mockito.Mockito.doThrow(ApiException.notFound("Product not found."))
                .when(service)
                .delete(any(), eq(missing));
        mvc.perform(asUser(delete(PRODUCTS + "/" + missing))).andExpect(status().isNotFound());
    }

    // -- service --------------------------------------------------------------------------------------------

    @Nested
    class ServiceRules {

        private final UUID actor = UUID.randomUUID();
        private ProductRepository products;
        private CategoryRepository categories;
        private AuditService audit;
        private ProductService rules;
        private Product keyboard;
        private final UUID otherCategory = UUID.randomUUID();

        @BeforeEach
        void setUp() {
            products = mock(ProductRepository.class);
            categories = mock(CategoryRepository.class);
            audit = mock(AuditService.class);
            rules = new ProductService(products, categories, audit, Clock.fixed(NOW, ZoneOffset.UTC));
            keyboard = new Product("KB-001", "Keyboard", "Mechanical", 4999, CATEGORY, 5, true, CREATED);
            when(products.findById(keyboard.getId())).thenReturn(Optional.of(keyboard));
            when(products.findBySkuIgnoreCase(any())).thenReturn(Optional.empty());
            when(products.saveAndFlush(any(Product.class))).thenAnswer(call -> call.getArgument(0));
            when(categories.existsById(CATEGORY)).thenReturn(true);
            when(categories.existsById(otherCategory)).thenReturn(true);
        }

        private ProductRequests.Create create(String sku, UUID category) {
            return new ProductRequests.Create(sku, "Mouse", null, 1500L, category, null, null);
        }

        private ProductRequests.Update update(
                String sku,
                String name,
                Patch<String> description,
                Long price,
                UUID category,
                Integer stock,
                Boolean active) {
            return new ProductRequests.Update(sku, name, description, price, category, stock, active);
        }

        @SuppressWarnings("unchecked")
        private Map<String, Object> captured(ArgumentCaptor<Map<String, ?>> captor) {
            return (Map<String, Object>) captor.getValue();
        }

        private void assertStatus(Runnable call, int expected) {
            assertThatThrownBy(call::run)
                    .isInstanceOfSatisfying(
                            ApiException.class,
                            e -> assertThat(e.status().value()).isEqualTo(expected));
        }

        @Test
        void everyWriteRunsInATransactionSoItsAuditEntryJoinsIt() {
            for (Method method : ProductService.class.getDeclaredMethods()) {
                if (java.lang.reflect.Modifier.isPublic(method.getModifiers())
                        && Set.of("create", "update", "delete").contains(method.getName())) {
                    Transactional tx = method.getAnnotation(Transactional.class);
                    assertThat(tx).as(method.getName()).isNotNull();
                    assertThat(tx.readOnly()).isFalse();
                }
            }
        }

        @Test
        void createAppliesDefaultsStoresAndAuditsTheProduct() {
            ProductView created = rules.create(actor, create("MS-001", CATEGORY));
            assertThat(created.stock()).isZero();
            assertThat(created.active()).isTrue();
            assertThat(created.createdAt()).isEqualTo(NOW);
            ArgumentCaptor<Map<String, ?>> fields = ArgumentCaptor.forClass(Map.class);
            verify(audit).recordCreate(eq(actor), eq(AuditEntityType.PRODUCT), eq(created.id()), fields.capture());
            assertThat(captured(fields))
                    .containsEntry("sku", "MS-001")
                    .containsEntry("price_cents", 1500L)
                    .containsEntry("category_id", CATEGORY.toString())
                    .containsEntry("stock", 0)
                    .containsEntry("active", true)
                    .containsEntry("description", null);
        }

        @Test
        void createWithATakenSkuIgnoringCaseIs409WithoutAuditEntry() {
            when(products.findBySkuIgnoreCase("kb-001")).thenReturn(Optional.of(keyboard));
            assertStatus(() -> rules.create(actor, create("kb-001", CATEGORY)), 409);
            verify(products, never()).saveAndFlush(any());
            verifyNoInteractions(audit);
        }

        @Test
        void createWithAnUnknownCategoryIs422UnknownReferenceOnCategoryId() {
            UUID unknown = UUID.randomUUID();
            assertThatThrownBy(() -> rules.create(actor, create("MS-001", unknown)))
                    .isInstanceOfSatisfying(ApiException.class, e -> {
                        assertThat(e.status().value()).isEqualTo(422);
                        assertThat(e.problem().errors()).hasSize(1);
                        assertThat(e.problem().errors().get(0).field()).isEqualTo("category_id");
                        assertThat(e.problem().errors().get(0).code()).isEqualTo("unknown_reference");
                    });
            verify(products, never()).saveAndFlush(any());
            verifyNoInteractions(audit);
        }

        @Test
        void aRaceOnTheSkuIndexIs409AndOnTheCategoryKeyIs422() {
            when(products.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("x"));
            assertStatus(() -> rules.create(actor, create("MS-001", CATEGORY)), 409);
            when(categories.existsById(CATEGORY)).thenReturn(true).thenReturn(false);
            assertStatus(() -> rules.create(actor, create("MS-002", CATEGORY)), 422);
            verifyNoInteractions(audit);
        }

        @Test
        void updateChangesTheGivenFieldsAndAuditsOnlyWhatChanged() {
            ProductView view = rules.update(
                    actor, keyboard.getId(), update(null, "Keyboard v2", null, 5999L, otherCategory, null, false));
            assertThat(view.name()).isEqualTo("Keyboard v2");
            assertThat(view.priceCents()).isEqualTo(5999);
            assertThat(view.categoryId()).isEqualTo(otherCategory);
            assertThat(view.active()).isFalse();
            assertThat(view.sku()).isEqualTo("KB-001");
            assertThat(view.stock()).isEqualTo(5);
            assertThat(view.createdAt()).isEqualTo(CREATED);
            assertThat(view.updatedAt()).isEqualTo(NOW);
            ArgumentCaptor<Map<String, ?>> before = ArgumentCaptor.forClass(Map.class);
            ArgumentCaptor<Map<String, ?>> after = ArgumentCaptor.forClass(Map.class);
            verify(audit)
                    .recordUpdate(
                            eq(actor),
                            eq(AuditEntityType.PRODUCT),
                            eq(keyboard.getId()),
                            before.capture(),
                            after.capture());
            assertThat(captured(before))
                    .containsEntry("name", "Keyboard")
                    .containsEntry("price_cents", 4999L)
                    .containsEntry("active", true);
            assertThat(captured(after))
                    .containsEntry("name", "Keyboard v2")
                    .containsEntry("price_cents", 5999L)
                    .containsEntry("active", false);
        }

        @Test
        void aNullDescriptionClearsItAndAnAbsentOneKeepsIt() {
            assertThat(rules.update(actor, keyboard.getId(), update(null, null, Patch.ofNull(), null, null, null, null))
                            .description())
                    .isNull();
            Product other = new Product("MS-001", "Mouse", "Optical", 1, CATEGORY, 0, true, CREATED);
            when(products.findById(other.getId())).thenReturn(Optional.of(other));
            assertThat(rules.update(actor, other.getId(), update(null, "Mouse 2", null, null, null, null, null))
                            .description())
                    .isEqualTo("Optical");
        }

        @Test
        void aSkuMayChangeCaseButNotTakeAnotherProductsSku() {
            when(products.findBySkuIgnoreCase("kb-001")).thenReturn(Optional.of(keyboard));
            assertThat(rules.update(actor, keyboard.getId(), update("kb-001", null, null, null, null, null, null))
                            .sku())
                    .isEqualTo("kb-001");
            Product other = new Product("MS-001", "Mouse", null, 1, CATEGORY, 0, true, CREATED);
            when(products.findBySkuIgnoreCase("MS-001")).thenReturn(Optional.of(other));
            assertStatus(
                    () -> rules.update(actor, keyboard.getId(), update("MS-001", null, null, null, null, null, null)),
                    409);
        }

        @Test
        void updateWithAnUnknownCategoryIs422AndChangesNothing() {
            assertStatus(
                    () -> rules.update(
                            actor, keyboard.getId(), update(null, "X", null, null, UUID.randomUUID(), null, null)),
                    422);
            assertThat(keyboard.getName()).isEqualTo("Keyboard");
            verifyNoInteractions(audit);
        }

        @Test
        void updateOrDeleteOfAMissingProductIs404() {
            UUID missing = UUID.randomUUID();
            when(products.findById(missing)).thenReturn(Optional.empty());
            for (Runnable call : List.<Runnable>of(
                    () -> rules.get(missing),
                    () -> rules.update(actor, missing, update(null, "X", null, null, null, null, null)),
                    () -> rules.delete(actor, missing))) {
                assertStatus(call, 404);
            }
            verifyNoInteractions(audit);
        }

        @Test
        void deleteRemovesAndAuditsTheProductWithItsFields() {
            rules.delete(actor, keyboard.getId());
            verify(products).delete(keyboard);
            ArgumentCaptor<Map<String, ?>> fields = ArgumentCaptor.forClass(Map.class);
            verify(audit).recordDelete(eq(actor), eq(AuditEntityType.PRODUCT), eq(keyboard.getId()), fields.capture());
            assertThat(captured(fields)).containsEntry("sku", "KB-001").containsEntry("stock", 5);
        }
    }
}
