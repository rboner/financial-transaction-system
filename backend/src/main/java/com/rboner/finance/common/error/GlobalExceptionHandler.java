package com.rboner.finance.common.error;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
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

@RestControllerAdvice
class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ProblemFactory problems;
    private final MessageSource messages;

    GlobalExceptionHandler(ProblemFactory problems, MessageSource messages) {
        this.problems = problems;
        this.messages = messages;
    }

    @ExceptionHandler(ApiException.class)
    ProblemDetail handleApi(ApiException ex) {
        if (ex.code().status().is5xxServerError()) {
            log.error("Request failed with {}: {}", ex.code(), ex.getMessage());
        } else {
            log.info("Request rejected with {}: {}", ex.code(), ex.getMessage());
        }
        ProblemDetail problem = problems.create(ex.code(), ex.getMessage());
        ex.details().forEach(problem::setProperty);
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleBodyValidation(MethodArgumentNotValidException ex) {
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::fieldError)
                .toList();
        return validationProblem(errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ProblemDetail handleParameterValidation(HandlerMethodValidationException ex) {
        List<Map<String, String>> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result instanceof ParameterErrors bodyErrors
                        ? bodyErrors.getFieldErrors().stream().map(GlobalExceptionHandler::fieldError)
                        : result.getResolvableErrors().stream().map(error -> Map.of(
                                "field", String.valueOf(result.getMethodParameter().getParameterName()),
                                "message", String.valueOf(error.getDefaultMessage()))))
                .toList();
        return validationProblem(errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String message = messages.getMessage("finance.validation.invalidValue", null, LocaleContextHolder.getLocale());
        return validationProblem(List.of(Map.of("field", ex.getName(), "message", message)));
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, PropertyReferenceException.class})
    ProblemDetail handleBadParameter(Exception ex) {
        return problems.create(ErrorCode.VALIDATION_FAILED, ex.getMessage());
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ProblemDetail handleMissingHeader(MissingRequestHeaderException ex) {
        if ("Idempotency-Key".equalsIgnoreCase(ex.getHeaderName())) {
            return problems.create(ErrorCode.IDEMPOTENCY_KEY_MISSING);
        }
        return problems.create(ErrorCode.VALIDATION_FAILED, ex.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleUnreadable(HttpMessageNotReadableException ex) {
        return problems.create(ErrorCode.MALFORMED_REQUEST);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        return problems.create(ErrorCode.CONCURRENT_MODIFICATION);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ProblemDetail handleNoResource(NoResourceFoundException ex) {
        return problems.create(HttpStatus.NOT_FOUND, "NOT_FOUND", "No endpoint " + ex.getResourcePath());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        if (ex instanceof ErrorResponse response) {
            return frameworkProblem(ex, response);
        }
        log.error("Unexpected error", ex);
        return ResponseEntity.internalServerError().body(problems.create(ErrorCode.INTERNAL_ERROR));
    }

    private ResponseEntity<ProblemDetail> frameworkProblem(Exception ex, ErrorResponse response) {
        HttpStatusCode status = response.getStatusCode();
        if (status.is5xxServerError()) {
            log.error("Request failed with {}", status, ex);
            return ResponseEntity.internalServerError().body(problems.create(ErrorCode.INTERNAL_ERROR));
        }
        log.info("Request rejected with {}: {}", status, ex.getMessage());
        HttpStatus known = HttpStatus.resolve(status.value());
        String code = known != null ? known.name() : "HTTP_" + status.value();
        return ResponseEntity.status(status).headers(response.getHeaders())
                .body(problems.create(status, code, response.getBody().getDetail()));
    }

    private ProblemDetail validationProblem(List<Map<String, String>> errors) {
        ProblemDetail problem = problems.create(ErrorCode.VALIDATION_FAILED);
        problem.setProperty("errors", errors);
        return problem;
    }

    private static Map<String, String> fieldError(FieldError error) {
        return Map.of("field", error.getField(), "message", String.valueOf(error.getDefaultMessage()));
    }
}
