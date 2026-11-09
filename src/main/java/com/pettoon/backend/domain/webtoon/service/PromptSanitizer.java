package com.pettoon.backend.domain.webtoon.service;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * 사용자가 쓴 상황 설명을 이미지 모델에 넘기기 전에 정리한다.
 *
 * <p>상황 설명은 프롬프트에서 따옴표 안의 "장면 설명"으로만 붙는다(GenerationPrompt). 그 따옴표를 닫거나
 * 지시처럼 보이게 만드는 문자, 눈에 보이지 않는 문자, 그림에 글자로 찍힐 수 있는 연락처·주소를 지운다.
 * 원문은 DB에 그대로 남기고(일기 기본값), 모델에 보내는 글에만 적용한다.
 */
final class PromptSanitizer {

    /** 눈에 보이지 않는 서식 문자(제로폭 공백, 방향 지정 문자 등). 글자 사이에 끼워 넣는 우회를 막으려고 아예 지운다. */
    private static final Pattern INVISIBLE = Pattern.compile("\\p{Cf}+");

    /** 줄바꿈 등 제어문자. 단어가 붙지 않게 공백으로 바꾼다. */
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}+");

    /** 따옴표·괄호류와 백슬래시·백틱. 전각 문자는 정규화(NFKC)로 먼저 반각이 된다. */
    private static final Pattern QUOTES = Pattern.compile("[\"\\\\`“”„‟«»‹›「」『』〝〞〟]+");

    private static final Pattern URL = Pattern.compile(
            "(?i)\\b(?:https?://|www\\.)\\S+"
                    + "|\\b[\\w-]+(?:\\.[\\w-]+)*\\.(?:com|net|org|kr|io|co|me|ly|xyz|app|dev|shop|link|site|info|biz)"
                    + "(?:/\\S*)?\\b");

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+");

    /** 국내 전화번호(+82 포함)와, 9자리 이상 이어진 숫자 */
    private static final Pattern PHONE = Pattern.compile(
            "(?:\\+?82[-\\s.]?|\\b0)\\d{1,2}[-\\s.]?\\d{3,4}[-\\s.]?\\d{4}\\b|\\b\\d{9,}\\b");

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private PromptSanitizer() {
    }

    /** 정리한 글. null이거나 정리 후 비면 빈 문자열이다. */
    static String plain(String text) {
        if (text == null) {
            return "";
        }
        String result = Normalizer.normalize(text, Normalizer.Form.NFKC);
        // 보이지 않는 문자를 먼저 지워야 "ht​tp" 같은 우회를 아래 패턴이 잡는다
        result = INVISIBLE.matcher(result).replaceAll("");
        result = CONTROL.matcher(result).replaceAll(" ");
        result = EMAIL.matcher(result).replaceAll(" ");
        result = URL.matcher(result).replaceAll(" ");
        result = PHONE.matcher(result).replaceAll(" ");
        result = QUOTES.matcher(result).replaceAll(" ");
        return SPACES.matcher(result).replaceAll(" ").trim();
    }
}
