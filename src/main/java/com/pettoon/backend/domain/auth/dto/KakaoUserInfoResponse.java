
package com.pettoon.backend.domain.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record KakaoUserInfoResponse(

        Long id,

        Properties properties,

        @JsonProperty("kakao_account")
        KakaoAccount kakaoAccount

) {

    public record Properties(
            String nickname
    ) {
    }

    public record KakaoAccount(
            String email
    ) {
    }
}
