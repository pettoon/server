package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebtoonDeleteServiceTest {

    @Mock
    private WebtoonRepository webtoonRepository;

    @Mock
    private WebtoonDeletionService deletionService;

    @InjectMocks
    private WebtoonDeleteService service;

    @Test
    void 내_만화를_공용_삭제_서비스로_지운다() {
        Webtoon webtoon = mock(Webtoon.class);
        when(webtoonRepository.findByIdAndUser_Id(5L, 1L)).thenReturn(Optional.of(webtoon));

        service.delete(1L, 5L);

        verify(deletionService).deleteWithStories(webtoon);
    }

    @Test
    void 내_만화가_아니면_404이고_아무것도_지우지_않는다() {
        when(webtoonRepository.findByIdAndUser_Id(5L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(2L, 5L))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.WEBTOON_NOT_FOUND));

        verifyNoInteractions(deletionService);
    }
}
