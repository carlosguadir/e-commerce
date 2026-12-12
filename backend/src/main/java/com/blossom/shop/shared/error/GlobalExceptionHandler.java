package com.blossom.shop.shared.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.ProblemDetail;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ApiProblemFactory problems;

    public GlobalExceptionHandler(ApiProblemFactory problems) {
        this.problems = problems;
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApi(ApiException exception) {
        ErrorCode code = exception.getCode();
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(code.status());
        if (code == ErrorCode.IDEMPOTENCY_IN_PROGRESS) {
            builder.header(org.springframework.http.HttpHeaders.RETRY_AFTER, "1");
        }
        return builder.body(problems.create(code, exception.getMessage()));
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ProblemDetail> handleInsufficientStock(InsufficientStockException exception) {
        ProblemDetail problem = problems.create(
                ErrorCode.INSUFFICIENT_STOCK, exception.getMessage());
        problem.setProperty("conflicts", exception.getConflicts());
        return ResponseEntity.status(ErrorCode.INSUFFICIENT_STOCK.status()).body(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException exception) {
        List<Map<String, String>> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(this::toFieldError)
                .toList();
        ProblemDetail problem = problems.create(
                ErrorCode.VALIDATION_ERROR,
                "Request validation failed");
        problems.withFieldErrors(problem, errors);
        return ResponseEntity.status(ErrorCode.VALIDATION_ERROR.status()).body(problem);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadable(HttpMessageNotReadableException exception) {
        return ResponseEntity.status(ErrorCode.MALFORMED_REQUEST.status())
                .body(problems.create(ErrorCode.MALFORMED_REQUEST, "Request body is missing or malformed"));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ProblemDetail> handleBadParameter(Exception exception) {
        return ResponseEntity.status(ErrorCode.MALFORMED_REQUEST.status())
                .body(problems.create(ErrorCode.MALFORMED_REQUEST, "Request parameter is malformed"));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(OptimisticLockingFailureException exception) {
        return ResponseEntity.status(ErrorCode.CONCURRENT_MODIFICATION.status())
                .body(problems.create(ErrorCode.CONCURRENT_MODIFICATION, "The resource was modified concurrently"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException exception) {
        return ResponseEntity.status(ErrorCode.FORBIDDEN.status())
                .body(problems.create(ErrorCode.FORBIDDEN, "Access denied"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception exception) {
        log.error("Unhandled exception", exception);
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.status())
                .body(problems.create(ErrorCode.INTERNAL_ERROR, "Unexpected error"));
    }

    private Map<String, String> toFieldError(FieldError error) {
        return Map.of(
                "field", error.getField(),
                "message", error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage());
    }
}
