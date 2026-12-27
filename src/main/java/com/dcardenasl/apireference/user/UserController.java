package com.dcardenasl.apireference.user;

import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.FieldError;
import com.dcardenasl.apireference.common.web.ListQuery;
import com.dcardenasl.apireference.common.web.PageResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

/**
 * User management (admin only) and the own profile (any user), Annex A.5. {@code /users/me} is a literal path, so it
 * wins over {@code /users/{id}}; a path id that is not a UUID is a 404.
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private static final String PATH = "/api/v1/users";

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<UserView> listUsers(
            @RequestParam(required = false) String page,
            @RequestParam(name = "per_page", required = false) String perPage,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String active) {
        ListQuery query = ListQuery.parse(page, perPage, sort, q, UserService.SORT_FIELDS, UserService.DEFAULT_SORT);
        List<FieldError> errors = new java.util.ArrayList<>();
        Role roleFilter = null;
        if (role != null && !role.isEmpty()) {
            roleFilter = switch (role) {
                case "admin" -> Role.ADMIN;
                case "user" -> Role.USER;
                default -> {
                    errors.add(FieldError.ofRejected("role", role, FieldError.INVALID_VALUE));
                    yield null;
                }
            };
        }
        Boolean activeFilter = null;
        if (active != null && !active.isEmpty()) {
            if (active.equals("true") || active.equals("false")) {
                activeFilter = Boolean.valueOf(active);
            } else {
                errors.add(FieldError.of("active", FieldError.INVALID_FORMAT));
            }
        }
        if (!errors.isEmpty()) {
            throw ApiException.validation(errors);
        }
        Page<UserView> result = service.list(query, new UserFilter(roleFilter, activeFilter));
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("role", role);
        filters.put("active", active);
        return PageResponse.of(result.getContent(), query, result.getTotalElements(), PATH, filters);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserView> createUser(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UserRequests.Create request) {
        UserView created = service.create(actor(jwt), request);
        return ResponseEntity.created(URI.create(PATH + "/" + created.id())).body(created);
    }

    @GetMapping("/me")
    public UserView getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        return service.me(actor(jwt));
    }

    @PatchMapping("/me")
    public UserView updateCurrentUser(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UserRequests.SelfUpdate request) {
        if (request.isEmpty()) {
            throw ApiException.validation("body", FieldError.REQUIRED);
        }
        List<FieldError> errors = new java.util.ArrayList<>();
        if (request.newPassword() != null && request.currentPassword() == null) {
            errors.add(FieldError.of("current_password", FieldError.REQUIRED));
        }
        if (request.currentPassword() != null && request.newPassword() == null) {
            errors.add(FieldError.of("new_password", FieldError.REQUIRED));
        }
        if (!errors.isEmpty()) {
            throw ApiException.validation(errors);
        }
        return service.updateMe(actor(jwt), request);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserView getUser(@PathVariable UUID id) {
        return service.get(id);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserView updateUser(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody UserRequests.Update request) {
        if (request.isEmpty()) {
            throw ApiException.validation("body", FieldError.REQUIRED);
        }
        return service.update(actor(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(actor(jwt), id);
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
