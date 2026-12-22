package com.dcardenasl.apireference.category;

import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.FieldError;
import com.dcardenasl.apireference.common.web.ListQuery;
import com.dcardenasl.apireference.common.web.PageResponse;
import jakarta.validation.Valid;
import java.net.URI;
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

/** Categories, open to any authenticated user (Annex A.5). A path id that is not a UUID is a 404. */
@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private static final String PATH = "/api/v1/categories";

    private final CategoryService service;

    public CategoryController(CategoryService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<CategoryView> listCategories(
            @RequestParam(required = false) String page,
            @RequestParam(name = "per_page", required = false) String perPage,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String q) {
        ListQuery query =
                ListQuery.parse(page, perPage, sort, q, CategoryService.SORT_FIELDS, CategoryService.DEFAULT_SORT);
        Page<CategoryView> result = service.list(query);
        return PageResponse.of(result.getContent(), query, result.getTotalElements(), PATH, Map.of());
    }

    @PostMapping
    public ResponseEntity<CategoryView> createCategory(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CategoryRequests.Create request) {
        CategoryView created = service.create(actor(jwt), request);
        return ResponseEntity.created(URI.create(PATH + "/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    public CategoryView getCategory(@PathVariable UUID id) {
        return service.get(id);
    }

    @PatchMapping("/{id}")
    public CategoryView updateCategory(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody CategoryRequests.Update request) {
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
    public void deleteCategory(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(actor(jwt), id);
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
