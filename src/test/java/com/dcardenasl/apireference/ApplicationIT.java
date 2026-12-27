package com.dcardenasl.apireference;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.jwt-secret=integration-test-secret-of-at-least-32-chars")
class ApplicationIT {

    @Test
    void contextLoads() {}
}
