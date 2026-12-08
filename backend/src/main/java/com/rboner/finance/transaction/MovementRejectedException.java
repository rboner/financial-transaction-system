package com.rboner.finance.transaction;

import com.rboner.finance.common.error.ErrorCode;

/**
 * A business rule stopped the posting. The posting transaction rolls back and the request is recorded as FAILED.
 */
class MovementRejectedException extends RuntimeException {

    private final ErrorCode code;

    MovementRejectedException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    ErrorCode code() {
        return code;
    }
}
