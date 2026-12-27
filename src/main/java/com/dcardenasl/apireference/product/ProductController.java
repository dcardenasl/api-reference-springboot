package com.dcardenasl.apireference.product;

import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.FieldError;
import com.dcardenasl.apireference.common.web.ListQuery;
import com.dcardenasl.apireference.common.web.PageResponse;
import jakarta.validation.Valid;
import java.math.BigInteger;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Products, open to any authenticated user (Annex A.5). A path id that is not a UUID is a 404. */
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private static final String PATH = "/api/v1/products";

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<ProductView> listProducts(
            @RequestParam(required = false) String page,
            @RequestParam(name = "per_page", required = false) String perPage,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String q,
            @RequestParam(name = "category_id", required = false) String categoryId,
            @RequestParam(required = false) String active,
            @RequestParam(name = "min_price_cents", required = false) String minPriceCents,
            @RequestParam(name = "max_price_cents", required = false) String maxPriceCents) {
        List<FieldError> errors = new ArrayList<>();
        ListQuery query = null;
        try {
            query = ListQuery.parse(page, perPage, sort, q, ProductService.SORT_FIELDS, ProductService.DEFAULT_SORT);
        } catch (ApiException invalidList) {
            errors.addAll(invalidList.problem().errors());
        }
        UUID categoryFilter = null;
        if (categoryId != null && !categoryId.isEmpty()) {
            try {
                categoryFilter = UUID.fromString(categoryId);
            } catch (IllegalArgumentException notAUuid) {
                errors.add(FieldError.of("category_id", FieldError.INVALID_FORMAT));
            }
        }
        Boolean activeFilter = null;
        if (active != null && !active.isEmpty()) {
            if (active.equals("true") || active.equals("false")) {
                activeFilter = Boolean.valueOf(active);
            } else {
                errors.add(FieldError.of("active", FieldError.INVALID_FORMAT));
            }
        }
        Long min = price("min_price_cents", minPriceCents, errors);
        Long max = price("max_price_cents", maxPriceCents, errors);
        if (!errors.isEmpty()) {
            throw ApiException.validation(errors);
        }
        Page<ProductView> result = service.list(query, new ProductFilter(categoryFilter, activeFilter, min, max));
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("category_id", categoryId);
        filters.put("active", active);
        filters.put("min_price_cents", minPriceCents);
        filters.put("max_price_cents", maxPriceCents);
        return PageResponse.of(result.getContent(), query, result.getTotalElements(), PATH, filters);
    }

    @PostMapping
    public ResponseEntity<ProductView> createProduct(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProductRequests.Create request) {
        ProductView created = service.create(actor(jwt), request);
        return ResponseEntity.created(URI.create(PATH + "/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    public ProductView getProduct(@PathVariable UUID id) {
        return service.get(id);
    }

    @PatchMapping("/{id}")
    public ProductView updateProduct(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ProductRequests.Update request) {
        if (request.isEmpty()) {
            throw ApiException.validation("body", FieldError.REQUIRED);
        }
        List<FieldError> errors = request.descriptionErrors();
        if (!errors.isEmpty()) {
            throw ApiException.validation(errors);
        }
        return service.update(actor(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(actor(jwt), id);
    }

    /** An integer &ge; 0: text that is not an integer is {@code invalid_format}, a negative or huge one {@code out_of_range}. */
    private static Long price(String name, String raw, List<FieldError> errors) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        if (!raw.matches("[+-]?\\d+")) {
            errors.add(FieldError.of(name, FieldError.INVALID_FORMAT));
            return null;
        }
        BigInteger value = new BigInteger(raw);
        if (value.signum() < 0 || value.bitLength() > 63) {
            errors.add(FieldError.of(name, FieldError.OUT_OF_RANGE));
            return null;
        }
        return value.longValueExact();
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
