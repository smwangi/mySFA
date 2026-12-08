package com.samwan.mysfa.shared.api;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI metadata. Every operation requires a bearer JWT; Swagger UI's "Authorize" button
 * accepts a token from the identity provider.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "mySFA API", version = "v1", description = "Sales force automation API"),
        security = @SecurityRequirement(name = OpenApiConfig.BEARER_JWT))
@SecurityScheme(name = OpenApiConfig.BEARER_JWT, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {

    static final String BEARER_JWT = "bearer-jwt";
}
