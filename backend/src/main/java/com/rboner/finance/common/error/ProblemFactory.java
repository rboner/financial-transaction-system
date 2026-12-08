package com.rboner.finance.common.error;

import com.rboner.finance.common.web.RequestIdFilter;
import java.time.Clock;
import org.slf4j.MDC;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/**
 * Builds the problem+json body shared by the exception handler and the security entry points, so every error
 * carries the same code, timestamp and request id.
 */
@Component
public class ProblemFactory {

    private final Clock clock;

    public ProblemFactory(Clock clock) {
        this.clock = clock;
    }

    public ProblemDetail create(ErrorCode code, String detail) {
        return create(code.status(), code.name(), detail);
    }

    public ProblemDetail create(ErrorCode code) {
        return create(code, code.defaultMessage());
    }

    public ProblemDetail create(HttpStatusCode status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(code);
        problem.setProperty("code", code);
        problem.setProperty("timestamp", clock.instant());
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        if (requestId != null) {
            problem.setProperty("requestId", requestId);
        }
        return problem;
    }
}
