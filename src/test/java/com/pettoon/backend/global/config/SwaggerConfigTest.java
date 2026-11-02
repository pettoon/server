package com.pettoon.backend.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.Test;

class SwaggerConfigTest {

    @Test
    void 서버_주소는_상대_경로라서_열린_주소로_호출한다() {
        OpenAPI openAPI = new SwaggerConfig().openAPI();

        assertThat(openAPI.getServers()).hasSize(1);
        assertThat(openAPI.getServers().get(0).getUrl()).isEqualTo("/");
    }
}
