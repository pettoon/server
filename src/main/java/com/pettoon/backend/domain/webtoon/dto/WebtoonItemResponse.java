package com.pettoon.backend.domain.webtoon.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 날짜별 조회(C-2)에서 내려주는 만화 한 건
 *
 * @param imageUrl 3컷 합성 이미지
 * @param cuts     컷 1~3 이미지. 홈·월별 캘린더는 컷을 따로 그린다
 * @param tags     해시태그 코드(WEBTOON_TAG)
 * @param tagNames 화면에 보여 줄 해시태그 이름. tags와 같은 순서
 */
public record WebtoonItemResponse(
        Long id,
        String imageUrl,
        List<String> cuts,
        String content,
        List<String> tags,
        List<String> tagNames,
        LocalDate recordDate
) {
}
