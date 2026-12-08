package com.samwan.mysfa;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Starts the whole application against real PostgreSQL: wiring, Flyway and schema validation. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class MySfaApplicationTests {

    @Test
    void contextLoads() {
    }
}
