package com.samwan.mysfa.shared.api;

import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.NotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.exc.UnrecognizedPropertyException;

/**
 * Turns every error into RFC 9457 problem+json with a {@link ProblemType} {@code type} URI and
 * {@code code} (ADR 0005). Validation failures list every invalid field:
 * <pre>{"status":400, "code":"validation-failed", "errors":{"name":"must not be blank"}}</pre>
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ProblemDetail apiException(ApiException e) {
        return e.type().problem(e.getMessage());
    }

    @ExceptionHandler(BusinessRuleViolation.class)
    ProblemDetail businessRule(BusinessRuleViolation e) {
        ProblemDetail problem = ProblemType.BUSINESS_RULE_VIOLATED.problem(e.getMessage());
        problem.setProperty("rule", e.code());
        return problem;
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e) {
        return ProblemType.NOT_FOUND.problem(e.getMessage());
    }

    @ExceptionHandler(AlreadyExistsException.class)
    ProblemDetail alreadyExists(AlreadyExistsException e) {
        return ProblemType.CONFLICT.problem(e.getMessage());
    }

    /** A database constraint caught what the application checks missed, e.g. a concurrent duplicate. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail dataIntegrity(DataIntegrityViolationException e) {
        log.info("Constraint violation: {}", e.getMostSpecificCause().getMessage());
        return ProblemType.CONFLICT.problem("The request conflicts with existing data.");
    }

    /** Validation outside request-body binding, e.g. of a merged PATCH document. */
    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail constraintViolation(ConstraintViolationException e) {
        Map<String, String> errors = new TreeMap<>();
        for (ConstraintViolation<?> violation : e.getConstraintViolations()) {
            errors.merge(violation.getPropertyPath().toString(), violation.getMessage(), (a, b) -> a + "; " + b);
        }
        ProblemDetail problem = ProblemType.VALIDATION_FAILED.problem("One or more fields are invalid.");
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail concurrentModification() {
        return ProblemType.PRECONDITION_FAILED.problem(
                "The resource was changed by someone else. Fetch it again and retry.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.merge(error.getField(), error.getDefaultMessage(), (a, b) -> a + "; " + b);
        }
        ProblemDetail problem = ProblemType.VALIDATION_FAILED.problem("One or more fields are invalid.");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = ex.getMostSpecificCause() instanceof UnrecognizedPropertyException unknown
                ? "Unknown property '" + unknown.getPropertyName() + "'."
                : "The request body is missing or is not valid JSON for this operation.";
        return handleExceptionInternal(ex, ProblemType.MALFORMED_REQUEST.problem(detail), headers, status, request);
    }

    /** Gives framework-raised errors (404, 405, 415, ...) a catalog type and code too. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (body == null && ex instanceof ErrorResponse errorResponse) {
            // Framework exceptions (404, 405, 415, ...) arrive without a body; build it as Spring would.
            body = errorResponse.updateAndGetBody(getMessageSource(), LocaleContextHolder.getLocale());
        }
        if (body instanceof ProblemDetail problem
                && (problem.getProperties() == null || !problem.getProperties().containsKey("code"))) {
            ProblemType type = ProblemType.forStatus(status.value());
            if (type != null) {
                type.describe(problem);
            }
        }
        if (status.is5xxServerError()) {
            log.error("Request failed", ex);
        }
        return super.handleExceptionInternal(ex, body, headers, status, request);
    }
}
