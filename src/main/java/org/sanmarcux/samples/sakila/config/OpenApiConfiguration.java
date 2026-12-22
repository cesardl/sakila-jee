package org.sanmarcux.samples.sakila.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * What springdoc cannot read from the controllers: the API's title and its JWT login.
 * <p>
 * Swagger UI is at {@code /swagger-ui.html} and the spec at {@code /v3/api-docs}. Every
 * operation needs the token, except those that opt out with an empty
 * {@code @SecurityRequirements}, like {@code POST /auth/token}.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Sakila API",
                // From the jar's manifest; "dev" when there is no jar (tests, IDE).
                version = "${spring.application.version:dev}",
                description = "REST API over the MySQL Sakila sample database. Responses are HAL."),
        security = @SecurityRequirement(name = "bearer"))
@SecurityScheme(
        name = "bearer",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Get a token from POST /auth/token, then paste its accessToken here.")
public class OpenApiConfiguration {
}
