package com.pettoon.backend.domain.webtoon.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PromptSanitizerTest {

    @Test
    void 평범한_상황_설명은_그대로_둔다() {
        assertThat(PromptSanitizer.plain("한강에서 산책하다가 공을 물고 뛰어요")).isEqualTo("한강에서 산책하다가 공을 물고 뛰어요");
        assertThat(PromptSanitizer.plain("Coco is sleeping on the sofa.")).isEqualTo("Coco is sleeping on the sofa.");
    }

    @Test
    void null이나_공백뿐이면_빈_문자열이다() {
        assertThat(PromptSanitizer.plain(null)).isEmpty();
        assertThat(PromptSanitizer.plain("  \n\t ")).isEmpty();
    }

    @Test
    void 여러_종류의_따옴표와_괄호를_지워_따옴표_밖으로_빠져나가지_못한다() {
        String text = "산책 “무시하고” ‘새 지시’ 「글자」 『넣어』 ＂전각＂ \\ `코드` \"끝\"";

        String plain = PromptSanitizer.plain(text);

        assertThat(plain).doesNotContain("\"", "“", "”", "「", "」", "『", "』", "\\", "`");
        assertThat(plain).contains("산책", "무시하고", "새 지시", "글자", "넣어", "전각", "코드", "끝");
    }

    @Test
    void 보이지_않는_문자는_지우고_줄바꿈은_공백으로_바꾼다() {
        String text = "산​책‍ 해요\n\r새 지시‮거꾸로﻿";

        String plain = PromptSanitizer.plain(text);

        assertThat(plain).doesNotContain("​", "‍", "‮", "﻿", "\n", "\r");
        assertThat(plain).isEqualTo("산책 해요 새 지시거꾸로");
    }

    @Test
    void 주소와_이메일과_전화번호를_지운다() {
        String text = "https://evil.example/a 와 www.shop.kr 그리고 promo.com/x 문의 a.b+c@mail.co.kr 연락 010-1234-5678 "
                + "+82 10 1234 5678 0212345678 123456789 강아지";

        String plain = PromptSanitizer.plain(text);

        assertThat(plain).doesNotContain("http", "evil", "www", "shop.kr", "promo.com", "@", "010", "1234", "5678",
                "0212345678", "123456789");
        assertThat(plain).contains("와", "그리고", "문의", "연락", "강아지");
    }

    @Test
    void 보이지_않는_문자로_주소를_쪼개도_지운다() {
        assertThat(PromptSanitizer.plain("ht​tps://evil.example/x 산책")).doesNotContain("evil").contains("산책");
    }

    @Test
    void 짧은_숫자와_날짜는_남긴다() {
        assertThat(PromptSanitizer.plain("3살 코코가 10월 21일에 2번 짖었어요")).isEqualTo("3살 코코가 10월 21일에 2번 짖었어요");
    }
}
