package com.dcardenasl.apireference.audit;

import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.FieldError;
import com.dcardenasl.apireference.common.web.ListQuery;
import com.dcardenasl.apireference.common.web.PageResponse;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only, admin-only access to the audit trail (Annex A.6). There are no write routes. */
@RestController
@RequestMapping("/api/v1/audit-entries")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    private static final String PATH = "/api/v1/audit-entries";

    private final AuditService service;

    public AuditController(AuditService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<AuditEntryView> listAuditEntries(
            @RequestParam(required = false) String page,
            @RequestParam(name = "per_page", required = false) String perPage,
            @RequestParam(required = false) String sort,
            @RequestParam(name = "entity_type", required = false) String entityType,
            @RequestParam(name = "entity_id", required = false) String entityId,
            @RequestParam(name = "actor_id", required = false) String actorId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        ListQuery query =
                ListQuery.parse(page, perPage, sort, null, AuditService.SORT_FIELDS, AuditService.DEFAULT_SORT);
        List<FieldError> errors = new ArrayList<>();
        AuditFilter filter = new AuditFilter(
                parse(
                        "entity_type",
                        entityType,
                        v -> AuditEntityType.parse(v).orElseThrow(),
                        FieldError.INVALID_VALUE,
                        errors),
                parse("entity_id", entityId, UUID::fromString, FieldError.INVALID_FORMAT, errors),
                parse("actor_id", actorId, UUID::fromString, FieldError.INVALID_FORMAT, errors),
                parse("action", action, v -> AuditAction.parse(v).orElseThrow(), FieldError.INVALID_VALUE, errors),
                parse("from", from, Instant::parse, FieldError.INVALID_FORMAT, errors),
                parse("to", to, Instant::parse, FieldError.INVALID_FORMAT, errors));
        if (!errors.isEmpty()) {
            throw ApiException.validation(errors);
        }
        Page<AuditEntryView> result = service.list(query, filter);
        Map<String, String> links = new LinkedHashMap<>();
        links.put("entity_type", entityType);
        links.put("entity_id", entityId);
        links.put("actor_id", actorId);
        links.put("action", action);
        links.put("from", from);
        links.put("to", to);
        return PageResponse.of(result.getContent(), query, result.getTotalElements(), PATH, links);
    }

    @GetMapping("/{id}")
    public AuditEntryView getAuditEntry(@PathVariable String id) {
        UUID uuid;
        try {
            uuid = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw notFound();
        }
        return service.find(uuid).orElseThrow(AuditController::notFound);
    }

    private static ApiException notFound() {
        return ApiException.notFound("Audit entry not found.");
    }

    private static <T> T parse(
            String name, String raw, Function<String, T> parser, String code, List<FieldError> errors) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return parser.apply(raw);
        } catch (IllegalArgumentException | java.util.NoSuchElementException | DateTimeParseException e) {
            errors.add(FieldError.ofRejected(name, raw, code));
            return null;
        }
    }
}
