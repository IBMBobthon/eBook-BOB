package com.bob.ebookstore.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI: /swagger-ui.html, JSON: /v3/api-docs (both under the /api/v1 context path). */
@Configuration
public class OpenApiConfig {

    public static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI ebookstoreOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("E-Bookstore Backend API")
                        .version("1.0.0")
                        .description("REST API for the E-Bookstore platform. Log in via POST /auth/login, "
                                + "then use the Authorize button with the returned access token. "
                                + "Errors use RFC 7807 application/problem+json.")
                        .license(new License().name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0.html")))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")));
    }
}
