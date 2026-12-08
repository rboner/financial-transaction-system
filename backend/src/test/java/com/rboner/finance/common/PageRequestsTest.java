package com.rboner.finance.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.web.PageRequests;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class PageRequestsTest {

    private static final Map<String, String> SORTABLE = Map.of("createdAt", "createdAt");

    @Test
    void sortsByTheRequestedFieldWithIdAsTieBreaker() {
        Pageable pageable = PageRequests.of(2, 25, "createdAt", Sort.Direction.DESC, SORTABLE);

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(25);
        assertThat(pageable.getSort().toList()).extracting(Sort.Order::getProperty).containsExactly("createdAt", "id");
    }

    @Test
    void rejectsUnknownSortFieldsAndOversizedPages() {
        assertThatThrownBy(() -> PageRequests.of(0, 20, "passwordHash", Sort.Direction.ASC, SORTABLE))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> PageRequests.of(0, PageRequests.MAX_PAGE_SIZE + 1, "createdAt",
                Sort.Direction.ASC, SORTABLE)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> PageRequests.of(-1, 20, "createdAt", Sort.Direction.ASC, SORTABLE))
                .isInstanceOf(ApiException.class);
    }
}
