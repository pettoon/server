package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.common.entity.CommonCode;
import com.pettoon.backend.domain.common.repository.CommonCodeRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StylePromptResolverTest {

    @Mock private CommonCodeRepository commonCodeRepository;

    private StylePromptResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new StylePromptResolver(commonCodeRepository);
    }

    private void stub(String code, String optionValue) {
        CommonCode commonCode = mock(CommonCode.class);
        when(commonCode.getOptionValue()).thenReturn(optionValue);
        when(commonCodeRepository.findByGroupCodeAndCodeAndActiveTrue("WEBTOON_STYLE", code))
                .thenReturn(Optional.of(commonCode));
    }

    @Test
    void 시험용_문구가_있으면_공통코드를_보지_않고_그대로_쓴다() {
        assertThat(resolver.resolve("LINE_ART", "  my test prompt  ")).isEqualTo("my test prompt");

        verifyNoInteractions(commonCodeRepository);
    }

    @Test
    void 시험용_문구가_비어_있으면_그림체의_공통코드_문구를_쓴다() {
        stub("LINE_ART", " line text ");

        assertThat(resolver.resolve("LINE_ART", "   ")).isEqualTo("line text");
        assertThat(resolver.resolve("LINE_ART", null)).isEqualTo("line text");
    }

    @Test
    void 모르는_그림체이거나_문구가_비어_있으면_기본_그림체_문구를_쓴다() {
        when(commonCodeRepository.findByGroupCodeAndCodeAndActiveTrue("WEBTOON_STYLE", "NEW_STYLE"))
                .thenReturn(Optional.empty());
        stub("EMPTY_STYLE", " ");
        stub("FLAT_COLOR", "flat text");

        assertThat(resolver.resolve("NEW_STYLE", null)).isEqualTo("flat text");
        assertThat(resolver.resolve("EMPTY_STYLE", null)).isEqualTo("flat text");
    }

    @Test
    void 기본_그림체_문구도_없으면_서버_오류이다() {
        when(commonCodeRepository.findByGroupCodeAndCodeAndActiveTrue(any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> resolver.resolve("LINE_ART", null))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INTERNAL_SERVER_ERROR));
    }
}
