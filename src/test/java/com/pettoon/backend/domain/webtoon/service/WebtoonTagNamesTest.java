package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.common.entity.CommonCode;
import com.pettoon.backend.domain.common.repository.CommonCodeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebtoonTagNamesTest {

    @Mock
    private CommonCodeRepository commonCodeRepository;

    @InjectMocks
    private WebtoonTagNames tagNames;

    private static CommonCode code(String code, String name) {
        CommonCode commonCode = mock(CommonCode.class);
        when(commonCode.getCode()).thenReturn(code);
        when(commonCode.getCodeName()).thenReturn(name);
        return commonCode;
    }

    @Test
    void 사용을_멈춘_코드까지_코드와_이름_표로_읽는다() {
        List<CommonCode> codes = List.of(code("HAPPY", "행복"), code("MISTAKE", "잘못함"));
        when(commonCodeRepository.findByGroupCode("WEBTOON_TAG")).thenReturn(codes);

        assertThat(tagNames.load()).containsOnly(Map.entry("HAPPY", "행복"), Map.entry("MISTAKE", "잘못함"));
    }

    @Test
    void 표에_없는_값은_그대로_두고_순서를_지킨다() {
        Map<String, String> names = Map.of("HAPPY", "행복", "SAD", "슬픔");

        assertThat(WebtoonTagNames.namesOf(List.of("SAD", "산책", "HAPPY"), names))
                .containsExactly("슬픔", "산책", "행복");
        assertThat(WebtoonTagNames.namesOf(List.of(), names)).isEmpty();
    }
}
