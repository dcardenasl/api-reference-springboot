package com.dcardenasl.apireference.export;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

/** Job states of Annex A.4; they only advance: pending, running, then succeeded or failed. */
public enum JobStatus {
    PENDING,
    RUNNING,
    SUCCEEDED,
    FAILED;

    @JsonValue
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static JobStatus fromValue(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}
