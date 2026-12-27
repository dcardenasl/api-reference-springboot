package com.dcardenasl.apireference.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.ColumnTransformer;

/** One recorded write. Rows are only ever inserted: there is no setter and no write route. */
@Entity
@Table(name = "audit_entries")
public class AuditEntry {

    @Id
    private UUID id;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Column(nullable = false, updatable = false, length = 10)
    private String action;

    @Column(name = "entity_type", nullable = false, updatable = false, length = 10)
    private String entityType;

    @Column(name = "entity_id", nullable = false, updatable = false)
    private UUID entityId;

    /** The {@code {"before":..., "after":...}} document as JSON text; the column is {@code jsonb}. */
    @ColumnTransformer(read = "cast(changes as text)", write = "cast(? as jsonb)")
    @Column(nullable = false, updatable = false, columnDefinition = "jsonb")
    private String changes;

    protected AuditEntry() {}

    AuditEntry(
            Instant occurredAt,
            UUID actorId,
            AuditAction action,
            AuditEntityType entityType,
            UUID entityId,
            String changes) {
        this.id = UUID.randomUUID();
        this.occurredAt = occurredAt;
        this.actorId = actorId;
        this.action = action.value();
        this.entityType = entityType.value();
        this.entityId = entityId;
        this.changes = changes;
    }

    public UUID getId() {
        return id;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public String getChanges() {
        return changes;
    }
}
