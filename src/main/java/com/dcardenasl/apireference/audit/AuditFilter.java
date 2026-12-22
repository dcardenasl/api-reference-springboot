package com.dcardenasl.apireference.audit;

import java.time.Instant;
import java.util.UUID;

/** The optional filters of {@code listAuditEntries} (Annex A.6); a null field does not filter. */
public record AuditFilter(
        AuditEntityType entityType, UUID entityId, UUID actorId, AuditAction action, Instant from, Instant to) {}
