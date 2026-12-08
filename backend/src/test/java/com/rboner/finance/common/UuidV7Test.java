package com.rboner.finance.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.rboner.finance.common.id.UuidV7;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UuidV7Test {

    @Test
    void generatesVersion7UuidsThatSortByCreationTime() throws InterruptedException {
        UUID first = UuidV7.generate();
        Thread.sleep(2);
        UUID second = UuidV7.generate();

        assertThat(first.version()).isEqualTo(7);
        assertThat(first.variant()).isEqualTo(2);
        assertThat(first.toString()).isLessThan(second.toString());
    }
}
