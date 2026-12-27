package com.dcardenasl.apireference.common.web;

import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.FieldError;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * The parsed {@code page}, {@code per_page}, {@code sort} and {@code q} parameters of a listing (Annex A.3).
 * Invalid values collect into one 422 response.
 */
public record ListQuery(int page, int perPage, List<SortOrder> sort, String sortParam, String q) {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_PER_PAGE = 20;
    public static final int MAX_PER_PAGE = 100;
    public static final int MAX_Q_LENGTH = 200;

    /** One sort key; {@code field} is the API name (snake_case). */
    public record SortOrder(String field, boolean descending) {}

    /**
     * @param sortFields API names that may be sorted by, each allowed as {@code name} or {@code -name}
     * @param defaultSort sort used when {@code sort} is absent, for example {@code -created_at}
     */
    public static ListQuery parse(
            String page, String perPage, String sort, String q, Set<String> sortFields, String defaultSort) {
        List<FieldError> errors = new ArrayList<>();
        int pageNumber = parseInt("page", page, DEFAULT_PAGE, 1, Integer.MAX_VALUE, errors);
        int size = parseInt("per_page", perPage, DEFAULT_PER_PAGE, 1, MAX_PER_PAGE, errors);

        String sortValue = sort == null || sort.isEmpty() ? defaultSort : sort;
        boolean descending = sortValue.startsWith("-");
        String field = descending ? sortValue.substring(1) : sortValue;
        if (!sortFields.contains(field)) {
            errors.add(FieldError.ofRejected("sort", sortValue, FieldError.INVALID_VALUE));
        }

        String search = q == null || q.isBlank() ? null : q;
        if (search != null && search.indexOf('\0') >= 0) {
            errors.add(FieldError.of("q", FieldError.INVALID_FORMAT));
        } else if (search != null && search.codePointCount(0, search.length()) > MAX_Q_LENGTH) {
            errors.add(FieldError.of("q", FieldError.TOO_LONG));
        }
        if (!errors.isEmpty()) {
            throw ApiException.validation(errors);
        }

        List<SortOrder> order = new ArrayList<>();
        order.add(new SortOrder(field, descending));
        if (!field.equals("id")) {
            order.add(new SortOrder("id", false));
        }
        return new ListQuery(
                pageNumber, size, List.copyOf(order), sort == null || sort.isEmpty() ? null : sort, search);
    }

    private static int parseInt(String name, String raw, int fallback, int min, int max, List<FieldError> errors) {
        if (raw == null) {
            return fallback;
        }
        if (!raw.matches("[+-]?\\d+")) {
            errors.add(FieldError.of(name, FieldError.INVALID_FORMAT));
            return fallback;
        }
        BigInteger value = new BigInteger(raw);
        if (value.compareTo(BigInteger.valueOf(min)) < 0 || value.compareTo(BigInteger.valueOf(max)) > 0) {
            errors.add(FieldError.of(name, FieldError.OUT_OF_RANGE));
            return fallback;
        }
        return value.intValueExact();
    }

    /** The {@code LIKE} pattern for a case-insensitive substring search, or {@code null} when {@code q} is empty. */
    public String likePattern() {
        return q == null ? null : "%" + escapeLike(q.toLowerCase(java.util.Locale.ROOT)) + "%";
    }

    /** Escapes {@code \}, {@code %} and {@code _} so they match literally; use {@code ESCAPE '\'} in the query. */
    public static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** Spring Data page request with the sort list (the {@code id} tiebreak is already last). */
    public Pageable pageable() {
        List<Sort.Order> orders = sort.stream()
                .map(o -> new Sort.Order(o.descending() ? Sort.Direction.DESC : Sort.Direction.ASC, camel(o.field())))
                .toList();
        return PageRequest.of(page - 1, perPage, Sort.by(orders));
    }

    private static String camel(String snake) {
        StringBuilder out = new StringBuilder();
        boolean upper = false;
        for (char c : snake.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else {
                out.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return out.toString();
    }
}
