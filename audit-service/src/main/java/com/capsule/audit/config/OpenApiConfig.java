package com.capsule.audit.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI auditOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Audit Microservice API")
                        .description("Centralized immutable audit and activity logging engine for Return & Refund Platform")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Audit & Compliance Team")
                                .email("audit@capsule.com")));
    }
}
