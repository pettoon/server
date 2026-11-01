
package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "프로필 소개 수정 요청")
public record IntroductionUpdateRequest(

        @Schema(description = "프로필 소개 (최대 100자, 빈 문자열 허용)",
                example = "산책이랑 간식을 제일 좋아해요!")
        @NotNull(message = "소개는 필수 입력값입니다.")
        @Size(max = 100, message = "소개는 100자 이내로 입력해주세요.")
        String introduction

) {
}
