package com.rboner.finance.common.error;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Request validation failed"),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Request body could not be read"),
    IDEMPOTENCY_KEY_MISSING(HttpStatus.BAD_REQUEST, "Idempotency-Key header is required"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Authentication is required"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Username or password is incorrect"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "You are not allowed to access this resource"),
    CUSTOMER_NOT_FOUND(HttpStatus.NOT_FOUND, "Customer not found"),
    ACCOUNT_NOT_FOUND(HttpStatus.NOT_FOUND, "Account not found"),
    TRANSACTION_NOT_FOUND(HttpStatus.NOT_FOUND, "Transaction not found"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "A customer with this email already exists"),
    USERNAME_ALREADY_EXISTS(HttpStatus.CONFLICT, "This username is already taken"),
    TRANSACTION_IN_PROGRESS(HttpStatus.CONFLICT, "A request with this Idempotency-Key is still being processed"),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "The resource was modified by another request, reload and retry"),
    IDEMPOTENCY_KEY_REUSED(HttpStatus.UNPROCESSABLE_CONTENT, "This Idempotency-Key was already used for a different request"),
    INSUFFICIENT_FUNDS(HttpStatus.UNPROCESSABLE_CONTENT, "Account balance is not sufficient"),
    ACCOUNT_INACTIVE(HttpStatus.UNPROCESSABLE_CONTENT, "Account is not active"),
    CURRENCY_MISMATCH(HttpStatus.UNPROCESSABLE_CONTENT, "Accounts must use the same currency"),
    SAME_ACCOUNT(HttpStatus.UNPROCESSABLE_CONTENT, "Source and target accounts must be different"),
    AMOUNT_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_CONTENT, "Amount exceeds the single transaction limit"),
    LOCK_TIMEOUT(HttpStatus.SERVICE_UNAVAILABLE, "The account is busy, retry with a new Idempotency-Key"),
    PROCESSING_TIMEOUT(HttpStatus.SERVICE_UNAVAILABLE, "The transaction did not complete in time"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
