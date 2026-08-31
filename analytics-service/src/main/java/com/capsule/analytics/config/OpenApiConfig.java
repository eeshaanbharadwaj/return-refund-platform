package com.capsule.analytics.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI analyticsOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Analytics Microservice API")
                        .description("High-performance reporting, KPI calculation, SLA ageing, and disposition analytics engine")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Operations Analytics Team")
                                .email("analytics@capsule.com")));
    }
}
