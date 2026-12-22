package com.dcardenasl.apireference.audit;

import java.util.Locale;
import java.util.Optional;

/** The kind of entity an audit entry is about; the database and the API use the lowercase name. */
public enum AuditEntityType {
    USER,
    CATEGORY,
    PRODUCT;

    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<AuditEntityType> parse(String value) {
        for (AuditEntityType type : values()) {
            if (type.value().equals(value)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
