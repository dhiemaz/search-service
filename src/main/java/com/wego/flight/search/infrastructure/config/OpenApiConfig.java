package com.wego.flight.search.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Value("${openapi.server.url:http://localhost:8080}")
    private String serverUrl;

    @Value("${openapi.server.description:Local Development}")
    private String serverDescription;

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Flight Search API")
                        .description("Search flights across multiple providers and return aggregated, ranked results.")
                        .version("0.0.1")
                        .contact(new Contact()
                                .name("Wego Flight Team")))
                .servers(List.of(
                        new Server().url(serverUrl).description(serverDescription)));
    }
}