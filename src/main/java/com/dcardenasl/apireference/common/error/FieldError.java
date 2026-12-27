package com.dcardenasl.apireference.common.error;

/** One entry of the {@code errors} array of a 422 response (Annex A.2). Tests compare {@code field} and {@code code}. */
public record FieldError(String field, String code, String message) {

    public static final String REQUIRED = "required";
    public static final String INVALID_FORMAT = "invalid_format";
    public static final String TOO_SHORT = "too_short";
    public static final String TOO_LONG = "too_long";
    public static final String OUT_OF_RANGE = "out_of_range";
    public static final String INVALID_VALUE = "invalid_value";
    public static final String UNKNOWN_REFERENCE = "unknown_reference";
    public static final String UNKNOWN_FIELD = "unknown_field";

    public static FieldError of(String field, String code) {
        return new FieldError(field, code, defaultMessage(code));
    }

    /** A rejected query parameter: text that carries U+0000 is {@code invalid_format} whatever the parameter. */
    public static FieldError ofRejected(String field, String raw, String code) {
        return of(field, raw.indexOf('\0') >= 0 ? INVALID_FORMAT : code);
    }

    private static String defaultMessage(String code) {
        return switch (code) {
            case REQUIRED -> "This field is required.";
            case INVALID_FORMAT -> "The value has an invalid format.";
            case TOO_SHORT -> "The value is too short.";
            case TOO_LONG -> "The value is too long.";
            case OUT_OF_RANGE -> "The value is out of the allowed range.";
            case UNKNOWN_REFERENCE -> "The referenced resource does not exist.";
            case UNKNOWN_FIELD -> "This field is not accepted.";
            default -> "The value is not allowed.";
        };
    }
}
