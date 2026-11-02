package com.pettoon.backend.global.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Pettoon API")
                        .description("Pettoon API 명세서")
                        .version("v1"))
                // 서버 주소를 상대 경로로 둬서 Swagger UI가 열린 주소(CloudFront https, EC2 직접 접속, 로컬)로 그대로 호출하게 한다.
                // 비워 두면 springdoc이 요청의 Host로 만드는데, CloudFront 뒤에서는 http EC2 주소가 되어 https 페이지에서 막힌다.
                .servers(List.of(new Server().url("/").description("현재 접속한 주소")))
                .addSecurityItem(
                        new SecurityRequirement().addList("BearerAuth")
                )
                .schemaRequirement(
                        "bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                );
    }
}