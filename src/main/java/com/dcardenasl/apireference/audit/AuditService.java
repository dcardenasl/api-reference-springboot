package com.dcardenasl.apireference.audit;

import com.dcardenasl.apireference.common.web.ListQuery;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * The audit trail (Annex A.4). The write methods are called explicitly by the services of users, categories and
 * products (SB-D08) and join the caller's transaction: they require one ({@link Propagation#MANDATORY}), so the entry
 * commits or rolls back together with the write it describes. Field maps use the API names (snake_case).
 * A password, its hash or any key that names one is dropped before the entry is stored.
 */
@Service
public class AuditService {

    /** Sorts accepted by {@code listAuditEntries} (Annex A.6). */
    public static final Set<String> SORT_FIELDS = Set.of("occurred_at");

    public static final String DEFAULT_SORT = "-occurred_at";

    /** Fields every PATCH touches or never changes; they are not a change worth auditing on an update. */
    private static final Set<String> HOUSEKEEPING = Set.of("id", "created_at", "updated_at");

    private final AuditEntryRepository entries;
    private final JsonMapper json;
    private final Clock clock;

    public AuditService(AuditEntryRepository entries, JsonMapper json, Clock clock) {
        this.entries = entries;
        this.json = json;
        this.clock = clock;
    }

    /** Records a create: {@code before} is null and {@code after} holds the fields of the new resource. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordCreate(UUID actorId, AuditEntityType type, UUID entityId, Map<String, ?> created) {
        store(actorId, AuditAction.CREATE, type, entityId, null, clean(created));
    }

    /**
     * Records an update from the full field maps before and after the write. Only the fields whose value changed are
     * kept, in both maps and with the same keys.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordUpdate(
            UUID actorId, AuditEntityType type, UUID entityId, Map<String, ?> before, Map<String, ?> after) {
        Map<String, Object> from = clean(before);
        Map<String, Object> to = clean(after);
        Map<String, Object> changedBefore = new LinkedHashMap<>();
        Map<String, Object> changedAfter = new LinkedHashMap<>();
        Set<String> keys = new java.util.LinkedHashSet<>(from.keySet());
        keys.addAll(to.keySet());
        for (String key : keys) {
            if (HOUSEKEEPING.contains(key) || Objects.equals(from.get(key), to.get(key))) {
                continue;
            }
            changedBefore.put(key, from.get(key));
            changedAfter.put(key, to.get(key));
        }
        store(actorId, AuditAction.UPDATE, type, entityId, changedBefore, changedAfter);
    }

    /** Records a delete: {@code before} holds the fields of the removed resource and {@code after} is null. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordDelete(UUID actorId, AuditEntityType type, UUID entityId, Map<String, ?> deleted) {
        store(actorId, AuditAction.DELETE, type, entityId, clean(deleted), null);
    }

    @Transactional(readOnly = true)
    public Page<AuditEntryView> list(ListQuery query, AuditFilter filter) {
        return entries.findAll(matching(filter), query.pageable()).map(this::toView);
    }

    @Transactional(readOnly = true)
    public Optional<AuditEntryView> find(UUID id) {
        return entries.findById(id).map(this::toView);
    }

    private void store(
            UUID actorId,
            AuditAction action,
            AuditEntityType type,
            UUID entityId,
            Map<String, Object> before,
            Map<String, Object> after) {
        String changes = json.writeValueAsString(new AuditEntryView.Changes(before, after));
        entries.save(new AuditEntry(clock.instant(), actorId, action, type, entityId, changes));
    }

    /** A copy without any password or hash key; null values are kept because "was null" is information. */
    private static Map<String, Object> clean(Map<String, ?> fields) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (fields != null) {
            fields.forEach((key, value) -> {
                if (!key.toLowerCase(Locale.ROOT).contains("password")) {
                    out.put(key, value);
                }
            });
        }
        return out;
    }

    private static Specification<AuditEntry> matching(AuditFilter f) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (f.entityType() != null) {
                all.add(cb.equal(root.get("entityType"), f.entityType().value()));
            }
            if (f.entityId() != null) {
                all.add(cb.equal(root.get("entityId"), f.entityId()));
            }
            if (f.actorId() != null) {
                all.add(cb.equal(root.get("actorId"), f.actorId()));
            }
            if (f.action() != null) {
                all.add(cb.equal(root.get("action"), f.action().value()));
            }
            if (f.from() != null) {
                all.add(cb.greaterThanOrEqualTo(root.<java.time.Instant>get("occurredAt"), f.from()));
            }
            if (f.to() != null) {
                all.add(cb.lessThanOrEqualTo(root.<java.time.Instant>get("occurredAt"), f.to()));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }

    private AuditEntryView toView(AuditEntry e) {
        AuditEntryView.Changes changes = json.readValue(e.getChanges(), AuditEntryView.Changes.class);
        return new AuditEntryView(
                e.getId(),
                e.getOccurredAt(),
                e.getActorId(),
                e.getAction(),
                e.getEntityType(),
                e.getEntityId(),
                changes);
    }
}
