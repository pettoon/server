package com.pettoon.backend.domain.auth.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 스토어 검수(Google Play)용 로그인 설정. 검수자는 카카오 계정이 없어서 아이디와 비밀번호로 들어오게 한다.
 * 값은 서버 환경변수 REVIEW_LOGIN_ID, REVIEW_LOGIN_PASSWORD로만 받는다(파일·Git·채팅에 적지 않는다).
 * 둘 중 하나라도 비어 있으면 이 기능은 꺼진 것이다. 검수가 끝나면 환경변수를 지우고 재시작하면 닫힌다.
 *
 * @param loginId  검수 계정 아이디
 * @param password 검수 계정 비밀번호
 */
@ConfigurationProperties(prefix = "pettoon.review-login")
public record ReviewLoginProperties(String loginId, String password) {

    public boolean enabled() {
        return loginId != null && !loginId.isBlank() && password != null && !password.isBlank();
    }
}
