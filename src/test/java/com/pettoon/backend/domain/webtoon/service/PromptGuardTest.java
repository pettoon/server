package com.pettoon.backend.domain.webtoon.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pettoon.backend.global.ai.AiCallException;
import com.pettoon.backend.global.ai.TextModerator;
import com.pettoon.backend.global.ai.TextModerator.ModerationResult;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import java.util.List;
import org.junit.jupiter.api.Test;

class PromptGuardTest {

    private final TextModerator moderator = mock(TextModerator.class);
    private final PromptGuard guard = new PromptGuard(moderator);

    @Test
    void 걸리지_않으면_그대로_통과한다() {
        when(moderator.moderate("산책해요")).thenReturn(new ModerationResult(false, List.of()));

        assertThatCode(() -> guard.check(1L, "산책해요")).doesNotThrowAnyException();
    }

    @Test
    void 걸리면_INAPPROPRIATE_PROMPT로_거절한다() {
        when(moderator.moderate(anyString())).thenReturn(new ModerationResult(true, List.of("violence")));

        assertThatThrownBy(() -> guard.check(1L, "나쁜 장면"))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INAPPROPRIATE_PROMPT));
    }

    @Test
    void 모델이_받는_정리된_글을_검사한다() {
        when(moderator.moderate("산책 해요")).thenReturn(new ModerationResult(false, List.of()));

        guard.check(1L, "\"산​책\n해요\"");

        verify(moderator).moderate("산책 해요");
    }

    @Test
    void 비어_있으면_검사하지_않는다() {
        guard.check(1L, null);
        guard.check(1L, "   ");
        guard.check(1L, "​\"\"");

        verify(moderator, never()).moderate(anyString());
    }

    @Test
    void 검사_호출이_실패하면_막지_않고_진행한다() {
        when(moderator.moderate(anyString())).thenThrow(new AiCallException("timeout", 0, false));

        assertThatCode(() -> guard.check(1L, "산책해요")).doesNotThrowAnyException();
    }
}
