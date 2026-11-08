package dev.kartografia.routing;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "routing.preload=false")
class RoutingApplicationTests {
    @Test
    void contextLoads() {
        // Smoke test: the Spring context starts.
    }
}
