package com.dcardenasl.apireference.user;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

/** The two roles of the domain; the database and the API use the lowercase name. */
public enum Role {
    ADMIN,
    USER;

    @JsonValue
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Role fromValue(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}
