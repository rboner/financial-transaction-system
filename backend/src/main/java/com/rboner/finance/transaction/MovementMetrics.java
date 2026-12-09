package com.rboner.finance.transaction;

import com.rboner.finance.transaction.TransactionDtos.TransactionResponse;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

/**
 * Counts finished money movements by type, status and failure reason, and times how long posting took. Every tag
 * comes from an enum, so the number of time series stays small.
 */
@Component
class MovementMetrics {

    static final String COUNT = "finance.transactions";
    static final String POSTING_TIME = "finance.transactions.posting";

    private final MeterRegistry registry;

    MovementMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    Timer.Sample start() {
        return Timer.start(registry);
    }

    void finished(TransactionResponse result, Timer.Sample sample) {
        String type = result.type().name();
        String status = result.status().name();
        sample.stop(registry.timer(POSTING_TIME, "type", type, "status", status));
        String reason = result.failureCode() == null ? "none" : result.failureCode().name();
        registry.counter(COUNT, "type", type, "status", status, "reason", reason).increment();
    }
}
