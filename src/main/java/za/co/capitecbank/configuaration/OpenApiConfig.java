package za.co.capitecbank.configuaration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Fraud Rule Engine Service API")
                        .description("""
                                Category-based fraud scoring engine.
                                Each transaction is scored against up to 5 rules \
                                (Amount, Frequency, Velocity, Time, Profile Deviation).
                                Score 0–50 → LOW/PASS · 51–89 → MEDIUM/FLAG · 90–170 → HIGH/BLOCK.
                                """)
                        .version("2.0.0"))
                .addSecurityItem(new SecurityRequirement().addList("Bearer Authentication"))
                .components(new Components().addSecuritySchemes("Bearer Authentication",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .tags(java.util.List.of(
                        new io.swagger.v3.oas.models.tags.Tag()
                                .name("Customers")
                                .description("Register and retrieve customers — /api/customers/**"),
                        new io.swagger.v3.oas.models.tags.Tag()
                                .name("Transactions")
                                .description("Submit transactions for fraud scoring — POST /api/transactions"),
                        new io.swagger.v3.oas.models.tags.Tag()
                                .name("Assessments")
                                .description("Query fraud assessment results — GET /api/assessments/**"),
                        new io.swagger.v3.oas.models.tags.Tag()
                                .name("Rules")
                                .description("View and update category fraud rules — /api/rules/**")));
    }
}
