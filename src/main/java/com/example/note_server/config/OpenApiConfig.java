package com.example.note_server.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 在 Swagger 页面右上角加一个 Authorize 按钮，
 * 填入登录拿到的 token 后，点 Try it out 会自动带上 Authorization 请求头。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI noteOpenAPI() {
        return new OpenAPI().components(new Components().addSecuritySchemes("bearerAuth",
                new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")));
    }
}
