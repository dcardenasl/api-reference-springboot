package com.dcardenasl.apireference.common.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Envelope of every listing: {@code data}, {@code meta} and {@code links} (Annex A.3). */
public record PageResponse<T>(List<T> data, Meta meta, Links links) {

    public record Meta(
            int page,
            @JsonProperty("per_page") int perPage,
            long total,
            @JsonProperty("total_pages") long totalPages) {}

    /** Relative links; {@code prev} and {@code next} are serialized as {@code null} when they do not exist. */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Links(String self, String first, String prev, String next, String last) {}

    /**
     * @param path the collection path, for example {@code /api/v1/products}
     * @param filters extra query parameters to keep in the links, in order; null values are skipped
     */
    public static <T> PageResponse<T> of(
            List<T> data, ListQuery query, long total, String path, Map<String, String> filters) {
        long perPage = query.perPage();
        long totalPages = total / perPage + (total % perPage == 0 ? 0 : 1);
        long lastPage = Math.max(totalPages, 1);
        Meta meta = new Meta(query.page(), query.perPage(), total, totalPages);
        String prev = query.page() > 1 ? link(path, Math.min(query.page() - 1, lastPage), query, filters) : null;
        String next = query.page() < totalPages ? link(path, query.page() + 1, query, filters) : null;
        Links links = new Links(
                link(path, query.page(), query, filters),
                link(path, 1, query, filters),
                prev,
                next,
                link(path, lastPage, query, filters));
        return new PageResponse<>(data, meta, links);
    }

    private static String link(String path, long page, ListQuery query, Map<String, String> filters) {
        StringBuilder url = new StringBuilder(path)
                .append("?page=")
                .append(page)
                .append("&per_page=")
                .append(query.perPage());
        if (query.sortParam() != null) {
            append(url, "sort", query.sortParam());
        }
        if (query.q() != null) {
            append(url, "q", query.q());
        }
        if (filters != null) {
            filters.forEach((name, value) -> {
                if (value != null) {
                    append(url, name, value);
                }
            });
        }
        return url.toString();
    }

    private static void append(StringBuilder url, String name, String value) {
        url.append('&').append(name).append('=').append(URLEncoder.encode(value, StandardCharsets.UTF_8));
    }
}
