package com.dcardenasl.apireference.common.web;

import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.FieldError;

/** Helpers for PATCH bodies built from {@link Patch} fields. */
public final class PatchSupport {

    private PatchSupport() {}

    /** True when the client sent the field, with a value or with JSON {@code null}. */
    public static boolean isPresent(Patch<?> field) {
        return field != null;
    }

    /** Rejects an empty patch ({@code {}}) with 422 {@code required} on {@code body} (Annex A.1). */
    public static void requireAny(Patch<?>... fields) {
        for (Patch<?> field : fields) {
            if (field != null) {
                return;
            }
        }
        throw ApiException.validation("body", FieldError.REQUIRED);
    }
}
