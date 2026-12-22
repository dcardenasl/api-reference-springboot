package com.dcardenasl.apireference.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import org.springframework.http.HttpStatus;

/** The body of every error response, served as {@code application/problem+json} (Annex A.2). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Problem(String type, String title, int status, String detail, List<FieldError> errors) {

    public static final String TYPE_PREFIX = "urn:api-reference:problem:";

    public static Problem of(HttpStatus status, String detail) {
        return new Problem(TYPE_PREFIX + slug(status), status.getReasonPhrase(), status.value(), detail, null);
    }

    public static Problem validation(List<FieldError> errors) {
        return new Problem(
                TYPE_PREFIX + "validation-error",
                "Validation failed",
                HttpStatus.UNPROCESSABLE_CONTENT.value(),
                "One or more fields are invalid.",
                List.copyOf(errors));
    }

    private static String slug(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> "bad-request";
            case UNAUTHORIZED -> "unauthorized";
            case FORBIDDEN -> "forbidden";
            case NOT_FOUND -> "not-found";
            case CONFLICT -> "conflict";
            case UNPROCESSABLE_CONTENT -> "validation-error";
            case INTERNAL_SERVER_ERROR -> "internal-error";
            default -> status.getReasonPhrase().toLowerCase().replace(' ', '-');
        };
    }
}
