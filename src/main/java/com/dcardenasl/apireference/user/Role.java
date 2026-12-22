package com.dcardenasl.apireference.user;

import java.util.Locale;

/** The two roles of the domain; the database and the API use the lowercase name. */
public enum Role {
    ADMIN,
    USER;

    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Role fromValue(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}
