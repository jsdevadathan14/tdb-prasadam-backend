package com.tdb.prasadam.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Title of the generated API docs: Swagger UI at /swagger-ui.html, the OpenAPI JSON at /v3/api-docs. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI().info(new Info()
                .title("Prasadam Pre-order Service")
                .description("Pre-order temple prasadam and collect it at a counter on a chosen date.")
                .version("v1"));
    }
}
