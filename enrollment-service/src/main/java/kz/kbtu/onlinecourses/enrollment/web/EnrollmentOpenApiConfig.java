package kz.kbtu.onlinecourses.enrollment.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EnrollmentOpenApiConfig {
    @Bean
    OpenAPI enrollmentOpenApi() {
        return new OpenAPI().info(new Info().title("Enrollment Service API").version("v1")
                        .description("Enrollment lifecycle, learning progress, and certificates"))
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
