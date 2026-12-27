package com.dcardenasl.apireference.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.FieldError;
import com.dcardenasl.apireference.common.error.GlobalExceptionHandler;
import com.dcardenasl.apireference.common.web.ListQuery;
import com.dcardenasl.apireference.common.web.PageResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProbeController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, JsonConfig.class})
class PageResponseTest {

    private static final Set<String> SORTS = Set.of("name", "created_at");

    @Autowired
    MockMvc mvc;

    private static ListQuery parse(String page, String perPage, String sort, String q) {
        return ListQuery.parse(page, perPage, sort, q, SORTS, "-created_at");
    }

    private static List<FieldError> errorsOf(String page, String perPage, String sort, String q) {
        try {
            parse(page, perPage, sort, q);
        } catch (ApiException ex) {
            return ex.problem().errors();
        }
        throw new AssertionError("expected a validation error");
    }

    @Test
    void defaultsAreFirstPageTwentyAndTheDefaultSort() {
        ListQuery query = parse(null, null, null, null);
        assertThat(query.page()).isEqualTo(1);
        assertThat(query.perPage()).isEqualTo(20);
        assertThat(query.sort())
                .containsExactly(new ListQuery.SortOrder("created_at", true), new ListQuery.SortOrder("id", false));
        assertThat(query.q()).isNull();
        assertThat(query.likePattern()).isNull();
    }

    @Test
    void limitsAreEnforcedWithFieldAndCode() {
        assertThat(errorsOf("0", null, null, null)).containsExactly(FieldError.of("page", "out_of_range"));
        assertThat(errorsOf("abc", null, null, null)).containsExactly(FieldError.of("page", "invalid_format"));
        assertThat(errorsOf(null, "0", null, null)).containsExactly(FieldError.of("per_page", "out_of_range"));
        assertThat(errorsOf(null, "101", null, null)).containsExactly(FieldError.of("per_page", "out_of_range"));
        assertThat(errorsOf(null, "x", null, null)).containsExactly(FieldError.of("per_page", "invalid_format"));
        assertThat(errorsOf("99999999999999999999", null, null, null))
                .containsExactly(FieldError.of("page", "out_of_range"));
        assertThat(parse("3", "100", null, null).perPage()).isEqualTo(100);
    }

    @Test
    void sortAcceptsListedValuesWithIdTiebreak() {
        assertThat(parse(null, null, "name", null).sort())
                .containsExactly(new ListQuery.SortOrder("name", false), new ListQuery.SortOrder("id", false));
        assertThat(parse(null, null, "-name", null).sort())
                .containsExactly(new ListQuery.SortOrder("name", true), new ListQuery.SortOrder("id", false));
        assertThat(errorsOf(null, null, "bogus", null)).containsExactly(FieldError.of("sort", "invalid_value"));
        assertThat(errorsOf(null, null, "-bogus", null)).containsExactly(FieldError.of("sort", "invalid_value"));
    }

    @Test
    void sortBecomesSpringSortWithIdLast() {
        var sort = parse(null, null, "-created_at", null).pageable().getSort();
        assertThat(sort.getOrderFor("createdAt").isDescending()).isTrue();
        assertThat(sort.getOrderFor("id").isAscending()).isTrue();
        assertThat(sort.stream().map(o -> o.getProperty())).containsExactly("createdAt", "id");
    }

    @Test
    void severalInvalidParametersAreReportedTogether() {
        assertThat(errorsOf("0", "500", "bogus", null))
                .extracting(FieldError::field)
                .containsExactly("page", "per_page", "sort");
    }

    @Test
    void qEscapesLikeWildcardsAndIgnoresEmpty() {
        assertThat(parse(null, null, null, "50%_off\\").likePattern()).isEqualTo("%50\\%\\_off\\\\%");
        assertThat(parse(null, null, null, "AbC").likePattern()).isEqualTo("%abc%");
        assertThat(parse(null, null, null, "").q()).isNull();
        assertThat(parse(null, null, null, "   ").q()).isNull();
        assertThat(parse(null, null, null, "a".repeat(200)).q()).hasSize(200);
        assertThat(errorsOf(null, null, null, "a".repeat(201))).containsExactly(FieldError.of("q", "too_long"));
    }

    @Test
    void metaAndLinksForAMiddlePage() {
        ListQuery query = parse("2", "20", "name", "ab c");
        PageResponse<String> page = PageResponse.of(List.of("x"), query, 45, "/api/v1/products", Map.of());
        assertThat(page.meta()).isEqualTo(new PageResponse.Meta(2, 20, 45, 3));
        assertThat(page.links().self()).isEqualTo("/api/v1/products?page=2&per_page=20&sort=name&q=ab+c");
        assertThat(page.links().first()).isEqualTo("/api/v1/products?page=1&per_page=20&sort=name&q=ab+c");
        assertThat(page.links().prev()).isEqualTo("/api/v1/products?page=1&per_page=20&sort=name&q=ab+c");
        assertThat(page.links().next()).isEqualTo("/api/v1/products?page=3&per_page=20&sort=name&q=ab+c");
        assertThat(page.links().last()).isEqualTo("/api/v1/products?page=3&per_page=20&sort=name&q=ab+c");
    }

    @Test
    void firstAndLastPagesHaveNullNeighbours() {
        PageResponse<String> first = PageResponse.of(List.of(), parse("1", "20", null, null), 3, "/p", null);
        assertThat(first.meta().totalPages()).isEqualTo(1);
        assertThat(first.links().prev()).isNull();
        assertThat(first.links().next()).isNull();
        assertThat(first.links().self()).isEqualTo("/p?page=1&per_page=20");
        assertThat(first.links().last()).isEqualTo("/p?page=1&per_page=20");
    }

    @Test
    void emptyResultHasZeroPagesAndLastPointsToPageOne() {
        PageResponse<String> empty = PageResponse.of(List.of(), parse(null, null, null, null), 0, "/p", null);
        assertThat(empty.meta().total()).isZero();
        assertThat(empty.meta().totalPages()).isZero();
        assertThat(empty.links().last()).isEqualTo("/p?page=1&per_page=20");
        assertThat(empty.links().next()).isNull();
        assertThat(empty.links().prev()).isNull();
    }

    @Test
    void pageBeyondTheLastKeepsAnExistingPrev() {
        PageResponse<String> page = PageResponse.of(List.of(), parse("9", "20", null, null), 45, "/p", null);
        assertThat(page.meta().totalPages()).isEqualTo(3);
        assertThat(page.links().next()).isNull();
        assertThat(page.links().prev()).isEqualTo("/p?page=3&per_page=20");
    }

    @Test
    void totalPagesIsCeiling() {
        assertThat(PageResponse.of(List.of(), parse(null, "10", null, null), 21, "/p", null)
                        .meta()
                        .totalPages())
                .isEqualTo(3);
        assertThat(PageResponse.of(List.of(), parse(null, "10", null, null), 20, "/p", null)
                        .meta()
                        .totalPages())
                .isEqualTo(2);
    }

    @Test
    void totalPagesDoesNotOverflowNearLongMax() {
        PageResponse<String> page =
                PageResponse.of(List.of(), parse(null, "100", null, null), Long.MAX_VALUE, "/p", null);
        assertThat(page.meta().totalPages()).isEqualTo(Long.MAX_VALUE / 100 + 1);
        assertThat(page.links().next()).isEqualTo("/p?page=2&per_page=100");
        assertThat(page.links().last()).isEqualTo("/p?page=" + (Long.MAX_VALUE / 100 + 1) + "&per_page=100");
    }

    @Test
    void serializedResponseFollowsAnnexShape() throws Exception {
        mvc.perform(get("/probe/list")
                        .param("page", "2")
                        .param("per_page", "10")
                        .param("role", "admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.meta.page").value(2))
                .andExpect(jsonPath("$.meta.per_page").value(10))
                .andExpect(jsonPath("$.meta.total").value(45))
                .andExpect(jsonPath("$.meta.total_pages").value(5))
                .andExpect(jsonPath("$.links.self").value("/probe/list?page=2&per_page=10&role=admin"))
                .andExpect(jsonPath("$.links.next").value("/probe/list?page=3&per_page=10&role=admin"));
        mvc.perform(get("/probe/list").param("page", "5").param("per_page", "10"))
                .andExpect(jsonPath("$.links.next").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.links", org.hamcrest.Matchers.hasKey("next")));
    }

    @Test
    void invalidListParametersAre422OverHttp() throws Exception {
        mvc.perform(get("/probe/list").param("per_page", "0"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("per_page"))
                .andExpect(jsonPath("$.errors[0].code").value("out_of_range"));
        mvc.perform(get("/probe/list").param("sort", "bogus"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("sort"))
                .andExpect(jsonPath("$.errors[0].code").value("invalid_value"));
        assertThatThrownBy(() -> parse("0", null, null, null)).isInstanceOf(ApiException.class);
    }
}
