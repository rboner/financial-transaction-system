package com.rboner.finance.common.error;

import java.util.Map;

/**
 * Serializable only because every Throwable is; the API speaks JSON and never serializes exceptions, so the
 * free-form details stay out of the serialized form.
 */
public class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ErrorCode code;
    private final transient Map<String, Object> details;

    public ApiException(ErrorCode code) {
        this(code, code.defaultMessage(), Map.of());
    }

    public ApiException(ErrorCode code, String message) {
        this(code, message, Map.of());
    }

    public ApiException(ErrorCode code, String message, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.details = Map.copyOf(details);
    }

    public ErrorCode code() {
        return code;
    }

    public Map<String, Object> details() {
        return details;
    }

    public static ApiException notFound(ErrorCode code, Object id) {
        return new ApiException(code, code.defaultMessage() + ": " + id);
    }
}
