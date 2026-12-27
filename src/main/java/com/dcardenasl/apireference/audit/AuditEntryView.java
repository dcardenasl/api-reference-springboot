package com.dcardenasl.apireference.audit;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** The {@code AuditEntry} response of Annex A.4. {@code actor_id}, {@code before} and {@code after} may be null. */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record AuditEntryView(
        UUID id, Instant occurredAt, UUID actorId, String action, String entityType, UUID entityId, Changes changes) {

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Changes(Map<String, Object> before, Map<String, Object> after) {}
}
