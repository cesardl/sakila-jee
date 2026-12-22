package org.sanmarcux.samples.sakila.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

/**
 * What springdoc cannot read from the controllers: the API's title and its JWT login.
 * <p>
 * Swagger UI is at {@code /swagger-ui.html} and the spec at {@code /v3/api-docs}. Every
 * operation needs the token, except those that opt out with an empty
 * {@code @SecurityRequirements}, like {@code POST /auth/token}.
 * <p>
 * The tags are listed here, in the order of the rental flow, so Swagger UI shows them in that
 * order; each controller only names its tag. Settings are in {@code springdoc.properties}.
 */
@Configuration
@PropertySource("classpath:springdoc.properties")
@OpenAPIDefinition(
        info = @Info(
                title = "Sakila API",
                // From the jar's manifest; "dev" when there is no jar (tests, IDE).
                version = "${spring.application.version:dev}",
                description = "REST API over the MySQL Sakila sample database. Responses are HAL."),
        security = @SecurityRequirement(name = "bearer"),
        tags = {
                @Tag(name = "Auth", description = "Log in here first, then paste the token into Authorize."),
                @Tag(name = "Films", description = "Search the catalogue and check free copies in your store."),
                @Tag(name = "Reservations", description = "Renting a DVD: hold a copy for 10 minutes, then confirm. "
                        + "Both steps are safe to retry."),
                @Tag(name = "Rentals", description = "Returning DVDs and tracking late ones."),
                @Tag(name = "Customers", description = "The store's customers."),
                @Tag(name = "Actors", description = "Actors and the films they appear in.")})
@SecurityScheme(
        name = "bearer",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Get a token from POST /auth/token, then paste its accessToken here.")
public class OpenApiConfiguration {
}
