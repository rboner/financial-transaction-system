package com.rboner.finance.support;

import com.rboner.finance.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Runs against a real PostgreSQL in Docker. Locking, triggers and constraints behave as in production, which an
 * in-memory database would not reproduce. Every test creates its own customers and accounts, so tests do not
 * depend on each other or on execution order and nothing needs to be cleaned up.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class, TestData.class})
public abstract class IntegrationTest {

    @Autowired
    protected TestData data;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected MutableClock clock;

    @AfterEach
    void resetClock() {
        clock.reset();
    }
}
