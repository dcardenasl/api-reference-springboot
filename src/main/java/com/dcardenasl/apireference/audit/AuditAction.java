package com.dcardenasl.apireference.audit;

import java.util.Locale;
import java.util.Optional;

/** The kind of write an audit entry records; the database and the API use the lowercase name. */
public enum AuditAction {
    CREATE,
    UPDATE,
    DELETE;

    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<AuditAction> parse(String value) {
        for (AuditAction action : values()) {
            if (action.value().equals(value)) {
                return Optional.of(action);
            }
        }
        return Optional.empty();
    }
}
