package com.pettoon.backend.domain.webtoon.dto;

/**
 * @param generationId 결과가 정해진 원래 생성 건(부모)의 ID. 만화 만들기 중이면 이 ID로 D-4(일기 저장)를 이어서 한다.
 * @param use          요청한 선택
 * @param webtoon      이미 저장된 만화일 때 갱신된 상세. 아직 저장 전(만화 만들기 중)이면 null
 */
public record RevisionSelectResponse(
        Long generationId,
        RevisionChoice use,
        WebtoonDetailResponse webtoon
) {
}
