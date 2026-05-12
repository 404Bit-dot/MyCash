package com.mycash.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

    private static final String API_DESCRIPTION =
            "MyCash 个人财务管理后端（MyBatis + 模块包结构）。\n\n"
                    + "Knife4j：访问 /doc.html 调试；Authorize 中填入 accessToken（先注册/登录）。\n"
                    + "OpenAPI JSON：GET /v3/api-docs";

    private static final String BEARER_DESCRIPTION =
            "JWT accessToken。Knife4j 右上角 Authorize 填入 token（一般只填 token 字符串即可）。";

    @Bean
    public OpenAPI mycashOpenAPI() {
        return new OpenAPI()
                .info(new Info().title("MyCash API").description(API_DESCRIPTION).version("v1"))
                .components(new Components()
                        .addSecuritySchemes(
                                "bearerAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description(BEARER_DESCRIPTION)));
    }
}
