package za.co.capitecbank;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Application context loads")
class FraudRuleEngineServiceApplicationTests {

    @Test
    @DisplayName("Spring context starts without errors")
    void contextLoads() {
        // Verifies all beans wire up correctly with no missing dependencies
    }
}
