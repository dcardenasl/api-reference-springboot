package com.dcardenasl.apireference.common.error;

import java.util.List;
import org.springframework.http.HttpStatus;

/** Thrown by services to produce an error response; {@link GlobalExceptionHandler} turns it into a problem. */
public class ApiException extends RuntimeException {

    private final transient Problem problem;

    private ApiException(Problem problem) {
        super(problem.detail());
        this.problem = problem;
    }

    public static ApiException notFound(String detail) {
        return new ApiException(Problem.of(HttpStatus.NOT_FOUND, detail));
    }

    public static ApiException conflict(String detail) {
        return new ApiException(Problem.of(HttpStatus.CONFLICT, detail));
    }

    public static ApiException badRequest(String detail) {
        return new ApiException(Problem.of(HttpStatus.BAD_REQUEST, detail));
    }

    public static ApiException validation(List<FieldError> errors) {
        return new ApiException(Problem.validation(errors));
    }

    public static ApiException validation(String field, String code) {
        return validation(List.of(FieldError.of(field, code)));
    }

    public Problem problem() {
        return problem;
    }

    public HttpStatus status() {
        return HttpStatus.valueOf(problem.status());
    }
}
