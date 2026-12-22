package com.tdb.prasadam.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Turns every exception into the one {@link ApiError} JSON shape. Never returns a stack trace. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final Comparator<ApiError.FieldError> BY_FIELD =
            Comparator.comparing(ApiError.FieldError::field).thenComparing(ApiError.FieldError::message);

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    // ---- 400: validation ----------------------------------------------------------------------

    /** {@code @Valid @RequestBody} failed: one entry per invalid field. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> bodyValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<ApiError.FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new ApiError.FieldError(e.getField(), e.getDefaultMessage()))
                .sorted(BY_FIELD).toList();
        return validationFailed(errors, req);
    }

    /**
     * Method validation (constraints on {@code @RequestParam}, {@code @PathVariable}, {@code @RequestHeader}).
     * When a method has such constraints Spring also validates its {@code @Valid @RequestBody} here, so a
     * body's errors ({@link ParameterErrors}) keep their own field names, not the parameter's.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ApiError> parameterValidation(HandlerMethodValidationException ex, HttpServletRequest req) {
        List<ApiError.FieldError> errors = ex.getParameterValidationResults().stream()
                .flatMap(r -> r instanceof ParameterErrors bodyErrors
                        ? bodyErrors.getFieldErrors().stream()
                                .map(e -> new ApiError.FieldError(e.getField(), e.getDefaultMessage()))
                        : r.getResolvableErrors().stream().map(e -> new ApiError.FieldError(
                                r.getMethodParameter().getParameterName(), e.getDefaultMessage())))
                .sorted(BY_FIELD).toList();
        return validationFailed(errors, req);
    }

    /** {@code @Validated} service-level or programmatic validation. */
    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ApiError> constraintViolation(ConstraintViolationException ex, HttpServletRequest req) {
        List<ApiError.FieldError> errors = ex.getConstraintViolations().stream()
                .map(v -> new ApiError.FieldError(lastNode(v.getPropertyPath().toString()), v.getMessage()))
                .sorted(BY_FIELD).toList();
        return validationFailed(errors, req);
    }

    /** A rule checked in the service (cross-field, clock or format rules) failed for one field. */
    @ExceptionHandler(InvalidFieldException.class)
    ResponseEntity<ApiError> invalidField(InvalidFieldException ex, HttpServletRequest req) {
        return validationFailed(List.of(new ApiError.FieldError(ex.getField(), ex.getMessage())), req);
    }

    /** A path variable or request parameter of the wrong type, e.g. {@code /items/abc} for a Long id. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> typeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        String expected = ex.getRequiredType() == null ? "a valid value" : ex.getRequiredType().getSimpleName();
        return validationFailed(List.of(new ApiError.FieldError(ex.getName(), "must be a valid " + expected)), req);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<ApiError> missingParameter(MissingServletRequestParameterException ex, HttpServletRequest req) {
        return validationFailed(List.of(new ApiError.FieldError(ex.getParameterName(), "is required")), req);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ApiError> missingHeader(MissingRequestHeaderException ex, HttpServletRequest req) {
        return validationFailed(List.of(new ApiError.FieldError(ex.getHeaderName(), "header is required")), req);
    }

    /** Missing body, malformed JSON, or a value Jackson cannot convert (bad date, unknown enum). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> unreadableBody(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Request body is missing or malformed JSON", List.of(), req);
    }

    // ---- 404 / 409: domain ---------------------------------------------------------------------

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<ApiError> notFound(NotFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), List.of(), req);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiError> noEndpoint(NoResourceFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "No endpoint " + req.getMethod() + " " + req.getRequestURI(), List.of(), req);
    }

    @ExceptionHandler(ConflictException.class)
    ResponseEntity<ApiError> conflict(ConflictException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), List.of(), req);
    }

    /** A DB constraint or lock decided a race (unique key, lock timeout, stale version): 409, not 500. */
    @ExceptionHandler({DataIntegrityViolationException.class, PessimisticLockingFailureException.class,
            OptimisticLockingFailureException.class})
    ResponseEntity<ApiError> concurrentConflict(Exception ex, HttpServletRequest req) {
        log.info("Write conflict on {} {}: {}", req.getMethod(), req.getRequestURI(), ex.getMessage());
        return build(HttpStatus.CONFLICT,
                "The request conflicts with the current state of the data; please retry", List.of(), req);
    }

    // ---- everything else -----------------------------------------------------------------------

    /**
     * Spring MVC's own errors (405, 406, 415, ...) keep their status; anything else is a 500 with a
     * generic message. The exception is logged, never returned.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception ex, HttpServletRequest req) {
        if (ex instanceof ErrorResponse springError && !springError.getStatusCode().is5xxServerError()) {
            String detail = springError.getBody().getDetail();
            return build(springError.getStatusCode(), detail == null ? "Request not supported" : detail, List.of(), req);
        }
        log.error("Unhandled error on {} {}", req.getMethod(), req.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error", List.of(), req);
    }

    private ResponseEntity<ApiError> validationFailed(List<ApiError.FieldError> errors, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Validation failed", errors, req);
    }

    private ResponseEntity<ApiError> build(HttpStatusCode status, String message, List<ApiError.FieldError> errors,
                                           HttpServletRequest req) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        String reason = resolved == null ? "Error" : resolved.getReasonPhrase();
        ApiError body = new ApiError(Instant.now(clock), status.value(), reason, message, req.getRequestURI(), errors);
        return ResponseEntity.status(status).body(body);
    }

    private static String lastNode(String propertyPath) {
        int dot = propertyPath.lastIndexOf('.');
        return dot < 0 ? propertyPath : propertyPath.substring(dot + 1);
    }
}
