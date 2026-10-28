package com.pettoon.backend.domain.user.dto;

/**
 * @param nickname    카카오에서 가져온 닉네임. 홈 인사말에 쓴다.
 * @param termsAgreed 이용약관, 개인정보 처리방침, 만 14세 이상 동의를 모두 마쳤는지
 * @param hasPet      반려동물을 등록했는지. 앱 시작 때 반려동물 등록 화면으로 보낼지 정하는 데 쓴다.
 */
public record UserMeResponse(
        Long id,
        String nickname,
        boolean termsAgreed,
        boolean hasPet
) {
}
