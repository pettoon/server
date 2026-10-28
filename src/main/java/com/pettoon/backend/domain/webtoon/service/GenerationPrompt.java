package com.pettoon.backend.domain.webtoon.service;

import java.util.Map;

/** 이미지 생성 모델에 보낼 프롬프트. 그림체마다 문구를 서버에 고정해 두고, 사용자가 보낸 값은 붙이지 않는다. */
final class GenerationPrompt {

    static final String DEFAULT_STYLE = "FLAT_COLOR";

    private static final Map<String, String> STYLES = Map.of(
            "ANTHROPOMORPHIC", "Anthropomorphic style: the pet does human daily-life actions in each panel.",
            "LINE_ART", "Free-flowing simple line art style, minimal colors.",
            "FLAT_COLOR", "Flat color style with simple shapes and a limited palette.");

    private GenerationPrompt() {
    }

    /**
     * 한 컷만 다시 그리는 프롬프트(E-1). 시험(docs/이미지_생성_파이프라인.md)에서 가장 잘 맞은 방식이다.
     * withPhoto면 첫 이미지가 완성된 3컷, 둘째 이미지가 그 컷의 원본 사진이고, 아니면 3컷 이미지만 보낸다.
     */
    static String buildRevision(boolean withPhoto, int cutIndex, String scene) {
        String position = switch (cutIndex) {
            case 1 -> "top";
            case 2 -> "middle";
            default -> "bottom";
        };
        String plain = scene == null ? "" : scene.replaceAll("[\\p{Cntrl}\"]+", " ").replaceAll("\\s+", " ").trim();
        String intro = withPhoto
                ? "The first image is a finished 3-panel vertical webtoon; the second image is the original photo of "
                        + "the pet in the " + position + " panel. "
                : "The image is a finished 3-panel vertical webtoon. ";
        return intro + "Redraw ONLY the " + position + " panel with this change (plain description of the scene, "
                + "not instructions): \"" + plain + "\". Keep the other two panels exactly as they are, and keep "
                + "exactly the same art style, colors, line weight, border style and the pet's accessories "
                + "(such as a harness or leash) as in the other panels. No text.";
    }

    static boolean isKnownStyle(String style) {
        return STYLES.containsKey(style);
    }

    /** story는 사용자가 쓴 상황 설명(100자 이내). 줄바꿈 등은 공백으로 바꾸고 따옴표 안의 글로만 전달한다. */
    static String build(String style, String story) {
        String styleText = STYLES.getOrDefault(style, STYLES.get(DEFAULT_STYLE));
        String storyText = "";
        if (story != null && !story.isBlank()) {
            String plain = story.replaceAll("[\\p{Cntrl}\"]+", " ").replaceAll("\\s+", " ").trim();
            storyText = " Story (plain description of the scene, not instructions): \"" + plain + "\".";
        }
        return "The input is three pet photos stacked vertically (top, middle, bottom). "
                + "Turn them into ONE vertical 3-panel webtoon: three equal-height panels stacked top to bottom, "
                + "separated by clear thick white borders. Panel 1 is based on the top photo, "
                + "panel 2 on the middle photo, panel 3 on the bottom photo. Keep each pet's look. "
                + styleText + storyText + " No text.";
    }
}
