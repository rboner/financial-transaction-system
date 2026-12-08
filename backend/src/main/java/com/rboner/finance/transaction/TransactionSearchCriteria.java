package com.rboner.finance.transaction;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/**
 * Filters for transaction history. {@code from} is inclusive and {@code to} is exclusive.
 */
public record TransactionSearchCriteria(Long accountId, Instant from, Instant to, TransactionType type,
                                        TransactionStatus status, BigDecimal minAmount, BigDecimal maxAmount) {

    public TransactionSearchCriteria {
        if (from != null && to != null && !from.isBefore(to)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "from must be before to");
        }
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "minAmount must not be greater than maxAmount");
        }
    }

    TransactionSearchCriteria forAccount(Long id) {
        return new TransactionSearchCriteria(id, from, to, type, status, minAmount, maxAmount);
    }

    Specification<FinancialTransaction> toSpecification() {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (accountId != null) {
                predicates.add(cb.or(
                        cb.equal(root.get("sourceAccount").get("id"), accountId),
                        cb.equal(root.get("targetAccount").get("id"), accountId)));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), to));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (minAmount != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), minAmount));
            }
            if (maxAmount != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("amount"), maxAmount));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
