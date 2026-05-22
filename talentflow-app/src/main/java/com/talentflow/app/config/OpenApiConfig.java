package com.talentflow.app.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI talentFlowOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("TalentFlow AI API")
                        .version("1.0.0")
                        .description("REST API for the TalentFlow AI multi-agent HR recruitment platform. "
                                + "Provides endpoints for managing recruitment pipelines, candidates, "
                                + "interviews, and feedback reports.")
                        .contact(new Contact()
                                .name("TalentFlow Engineering")
                                .email("engineering@talentflow.ai"))
                        .license(new License()
                                .name("Proprietary")
                                .url("https://talentflow.ai/license")));
    }
}
