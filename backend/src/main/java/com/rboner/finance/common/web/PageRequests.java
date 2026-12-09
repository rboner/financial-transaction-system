package com.rboner.finance.common.web;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Builds a validated Pageable from request parameters. The sorted overload accepts only whitelisted sort keys, so a
 * client cannot sort by arbitrary columns or probe entity internals.
 */
public final class PageRequests {

    public static final int MAX_PAGE_SIZE = 100;

    private PageRequests() {
    }

    public static PageRequest of(int page, int size) {
        if (page < 0) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "page must be zero or positive");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "page * size must not exceed " + Integer.MAX_VALUE);
        }
        return PageRequest.of(page, size);
    }

    public static Pageable of(int page, int size, String sortKey, Sort.Direction direction,
                              Map<String, String> sortableFields) {
        PageRequest pageRequest = of(page, size);
        String property = sortableFields.get(sortKey);
        if (property == null) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "sort must be one of " + sortableFields.keySet());
        }
        return pageRequest.withSort(Sort.by(direction, property).and(Sort.by(direction, "id")));
    }
}
