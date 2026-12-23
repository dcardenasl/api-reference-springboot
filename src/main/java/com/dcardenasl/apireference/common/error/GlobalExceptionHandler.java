package com.dcardenasl.apireference.common.error;

import jakarta.validation.ConstraintViolation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.exc.PropertyBindingException;

/**
 * The single place that turns exceptions into {@code application/problem+json} (Annex A.2). Spring's own MVC
 * exceptions are covered by the parent class; whatever is not mapped here becomes a 500 with no details.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> handleApi(ApiException ex) {
        return respond(ex.problem());
    }

    /** Security exceptions belong to the security filters, which answer with their own problem writers. */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    void rethrowSecurity(RuntimeException ex) {
        throw ex;
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return respond(Problem.of(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred."));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        if (status.is5xxServerError()) {
            log.error("Server error", ex);
            return respond(Problem.of(status, "An unexpected error occurred."), headers);
        }
        return respond(Problem.of(status, null), headers);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(Problem.of(HttpStatus.BAD_REQUEST, "The content type must be application/json."));
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(Problem.of(HttpStatus.NOT_FOUND, "The resource was not found."));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Throwable cause = ex.getCause();
        if (cause instanceof PropertyBindingException unknown) {
            String name = unknown.getPropertyName();
            return respond(
                    Problem.validation(List.of(FieldError.of(jsonPath(unknown, name), FieldError.UNKNOWN_FIELD))));
        }
        if (cause instanceof MismatchedInputException mismatch
                && !mismatch.getPath().isEmpty()) {
            String code = mismatch instanceof InvalidFormatException invalid
                            && invalid.getTargetType() != null
                            && invalid.getTargetType().isEnum()
                            && String.valueOf(invalid.getValue()).indexOf('\0') < 0
                    ? FieldError.INVALID_VALUE
                    : FieldError.INVALID_FORMAT;
            return respond(Problem.validation(List.of(FieldError.of(jsonPath(mismatch, null), code))));
        }
        return respond(Problem.of(HttpStatus.BAD_REQUEST, "The request body is not a valid JSON object."));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldError> errors = new ArrayList<>();
        for (ObjectError error : ex.getBindingResult().getAllErrors()) {
            String field =
                    error instanceof org.springframework.validation.FieldError fe ? toSnakeCase(fe.getField()) : "body";
            errors.add(FieldError.of(field, codeOf(error)));
        }
        return respond(Problem.validation(errors));
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldError> errors = new ArrayList<>();
        ex.getParameterValidationResults().forEach(result -> {
            MethodParameter parameter = result.getMethodParameter();
            String name = parameter.getParameterName() == null ? "body" : toSnakeCase(parameter.getParameterName());
            result.getResolvableErrors().forEach(error -> errors.add(FieldError.of(name, codeOf(error))));
        });
        return respond(Problem.validation(errors));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        return respond(Problem.validation(List.of(FieldError.of(ex.getParameterName(), FieldError.REQUIRED))));
    }

    /** A path id that is not a UUID is a 404; a query parameter of the wrong type is a 422. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            if (mismatch.getParameter().hasParameterAnnotation(PathVariable.class)) {
                return respond(Problem.of(HttpStatus.NOT_FOUND, "The resource was not found."));
            }
            return respond(Problem.validation(List.of(FieldError.of(mismatch.getName(), FieldError.INVALID_FORMAT))));
        }
        return respond(Problem.validation(List.of(FieldError.of("body", FieldError.INVALID_FORMAT))));
    }

    private static ResponseEntity<Object> respond(Problem problem) {
        return respond(problem, new HttpHeaders());
    }

    private static ResponseEntity<Object> respond(Problem problem, HttpHeaders extra) {
        HttpHeaders headers = new HttpHeaders();
        if (extra != null) {
            extra.forEach((name, values) -> {
                if (!HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(name)) {
                    headers.addAll(name, values);
                }
            });
        }
        headers.setContentType(ProblemWriter.PROBLEM_JSON);
        return new ResponseEntity<>(problem, headers, problem.status());
    }

    /** Dotted path of the JSON property that failed, as the client wrote it. */
    private static String jsonPath(JacksonException ex, String fallback) {
        List<String> parts = new ArrayList<>();
        for (JacksonException.Reference reference : ex.getPath()) {
            if (reference.getPropertyName() != null) {
                parts.add(reference.getPropertyName());
            } else if (reference.getIndex() >= 0 && !parts.isEmpty()) {
                int last = parts.size() - 1;
                parts.set(last, parts.get(last) + "[" + reference.getIndex() + "]");
            }
        }
        if (parts.isEmpty()) {
            return fallback == null ? "body" : fallback;
        }
        return String.join(".", parts);
    }

    /** Maps a Bean Validation constraint to one of the codes allowed by Annex A.2. */
    private static String codeOf(MessageSourceResolvable error) {
        String constraint = "";
        if (error instanceof ObjectError objectError && objectError.getCode() != null) {
            constraint = objectError.getCode();
        } else if (error.getCodes() != null && error.getCodes().length > 0) {
            String first = error.getCodes()[0];
            constraint = first.contains(".") ? first.substring(0, first.indexOf('.')) : first;
        }
        return switch (constraint) {
            case "NotNull", "NotBlank", "NotEmpty" -> FieldError.REQUIRED;
            case "Size", "Length" -> sizeCode(error);
            case "Min",
                    "Max",
                    "DecimalMin",
                    "DecimalMax",
                    "Range",
                    "Positive",
                    "PositiveOrZero",
                    "Negative",
                    "NegativeOrZero",
                    "Digits" -> FieldError.OUT_OF_RANGE;
            case "Email", "Pattern", "URL", "UUID" -> FieldError.INVALID_FORMAT;
            default -> FieldError.INVALID_VALUE;
        };
    }

    private static String sizeCode(MessageSourceResolvable error) {
        if (error instanceof ObjectError objectError) {
            ConstraintViolation<?> violation = objectError.unwrap(ConstraintViolation.class);
            Object min = violation.getConstraintDescriptor().getAttributes().get("min");
            Object value = violation.getInvalidValue();
            int length = value instanceof CharSequence text
                    ? text.length()
                    : value instanceof Collection<?> collection ? collection.size() : -1;
            if (min instanceof Integer minimum && length >= 0 && length < minimum) {
                return FieldError.TOO_SHORT;
            }
        }
        return FieldError.TOO_LONG;
    }

    static String toSnakeCase(String name) {
        StringBuilder out = new StringBuilder(name.length() + 4);
        for (char c : name.toCharArray()) {
            if (Character.isUpperCase(c)) {
                out.append('_').append(Character.toLowerCase(c));
            } else {
                out.append(c);
            }
        }
        return out.toString().toLowerCase(Locale.ROOT);
    }
}
