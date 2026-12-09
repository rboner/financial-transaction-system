package com.rboner.finance.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.web.PageRequests;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

    @ParameterizedTest
    @CsvSource({"0, 1", "0, 20", "0, 100", "21474836, 100"})
    void acceptsPagesFromZeroAndSizesFromOneToOneHundred(int page, int size) {
        Pageable pageable = PageRequests.of(page, size);

        assertThat(pageable.getPageNumber()).isEqualTo(page);
        assertThat(pageable.getPageSize()).isEqualTo(size);
    }

    @ParameterizedTest
    @CsvSource({"-1, 20", "0, 0", "0, 101"})
    void rejectsNegativePagesAndSizesOutsideOneToOneHundred(int page, int size) {
        assertThatThrownBy(() -> PageRequests.of(page, size))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_FAILED));
    }

    @Test
    void rejectsPagesWhoseOffsetDoesNotFitInAnInt() {
        assertThatThrownBy(() -> PageRequests.of(21474837, 100))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_FAILED));
    }

    @Test
    void anUnsortedPageStartsAtPageTimesSize() {
        Pageable pageable = PageRequests.of(3, 25);

        assertThat(pageable.getOffset()).isEqualTo(75);
        assertThat(pageable.getSort().isUnsorted()).isTrue();
    }

    @Test
    void rejectsUnknownSortFields() {
        assertThatThrownBy(() -> PageRequests.of(0, 20, "passwordHash", Sort.Direction.ASC, SORTABLE))
                .isInstanceOf(ApiException.class);
    }
}
