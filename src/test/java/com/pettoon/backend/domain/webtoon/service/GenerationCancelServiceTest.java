package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.dto.GenerationStatusResponse;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GenerationCancelServiceTest {

    @Mock
    private WebtoonGenerationRepository generationRepository;

    @Mock
    private GenerationJobRunner jobRunner;

    @InjectMocks
    private GenerationCancelService service;

    private WebtoonGeneration generation() {
        WebtoonGeneration generation = WebtoonGeneration.create(mock(User.class), mock(Pet.class), null, "LINE_ART",
                List.of("a", "b", "c"), LocalDate.of(2026, 10, 28), LocalDateTime.of(2026, 10, 28, 14, 30));
        ReflectionTestUtils.setField(generation, "id", 6L);
        return generation;
    }

    @Test
    void 호출_전에_중단하면_CANCELED가_되고_한도에서_빠진다() {
        WebtoonGeneration generation = generation();
        when(generationRepository.findByIdAndUserIdForUpdate(6L, 1L)).thenReturn(Optional.of(generation));
        when(jobRunner.isCalling(6L)).thenReturn(false);

        GenerationStatusResponse response = service.cancel(1L, 6L);

        assertThat(response.status()).isEqualTo("CANCELED");
        assertThat(generation.getAiRequestedAt()).isNull();
    }

    @Test
    void 호출_전에_중단한_컷_수정은_수정_기회를_돌려주려고_행을_지운다() {
        WebtoonGeneration revision = WebtoonGeneration.createRevision(generation(), 2, "x",
                LocalDateTime.of(2026, 10, 28, 14, 30));
        ReflectionTestUtils.setField(revision, "id", 9L);
        when(generationRepository.findByIdAndUserIdForUpdate(9L, 1L)).thenReturn(Optional.of(revision));
        when(jobRunner.isCalling(9L)).thenReturn(false);

        GenerationStatusResponse response = service.cancel(1L, 9L);

        assertThat(response.status()).isEqualTo("CANCELED");
        org.mockito.Mockito.verify(generationRepository).delete(revision);
    }

    @Test
    void 호출_중에_중단한_컷_수정은_수정_기회를_쓴_것이라_행을_남긴다() {
        WebtoonGeneration revision = WebtoonGeneration.createRevision(generation(), 2, "x",
                LocalDateTime.of(2026, 10, 28, 14, 30));
        ReflectionTestUtils.setField(revision, "id", 9L);
        when(generationRepository.findByIdAndUserIdForUpdate(9L, 1L)).thenReturn(Optional.of(revision));
        when(jobRunner.isCalling(9L)).thenReturn(true);

        service.cancel(1L, 9L);

        org.mockito.Mockito.verify(generationRepository, org.mockito.Mockito.never()).delete(
                org.mockito.ArgumentMatchers.any(WebtoonGeneration.class));
        assertThat(revision.getStatus()).isEqualTo("CANCELED");
    }

    @Test
    void 처음_생성_건은_중단해도_행을_지우지_않는다() {
        WebtoonGeneration generation = generation();
        when(generationRepository.findByIdAndUserIdForUpdate(6L, 1L)).thenReturn(Optional.of(generation));
        when(jobRunner.isCalling(6L)).thenReturn(false);

        service.cancel(1L, 6L);

        org.mockito.Mockito.verify(generationRepository, org.mockito.Mockito.never()).delete(
                org.mockito.ArgumentMatchers.any(WebtoonGeneration.class));
    }

    @Test
    void 이미_호출_중이면_CANCELED가_되지만_한도에는_남는다() {
        WebtoonGeneration generation = generation();
        when(generationRepository.findByIdAndUserIdForUpdate(6L, 1L)).thenReturn(Optional.of(generation));
        when(jobRunner.isCalling(6L)).thenReturn(true);

        GenerationStatusResponse response = service.cancel(1L, 6L);

        assertThat(response.status()).isEqualTo("CANCELED");
        assertThat(generation.getAiRequestedAt()).isNotNull();
    }

    @Test
    void 이미_중단된_건은_그대로_CANCELED를_돌려준다() {
        WebtoonGeneration generation = generation();
        generation.markCanceled();
        generation.clearAiRequest();
        when(generationRepository.findByIdAndUserIdForUpdate(6L, 1L)).thenReturn(Optional.of(generation));

        assertThat(service.cancel(1L, 6L).status()).isEqualTo("CANCELED");
    }

    @Test
    void 이미_끝난_건은_409이다() {
        WebtoonGeneration succeeded = generation();
        succeeded.markSucceeded("m", List.of("1", "2", "3"));
        WebtoonGeneration failed = generation();
        failed.markFailed("실패");
        when(generationRepository.findByIdAndUserIdForUpdate(6L, 1L))
                .thenReturn(Optional.of(succeeded), Optional.of(failed));

        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> service.cancel(1L, 6L))
                    .isInstanceOfSatisfying(CustomException.class, e ->
                            assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.GENERATION_NOT_CANCELABLE));
        }
        assertThat(succeeded.getStatus()).isEqualTo("SUCCEEDED");
        assertThat(failed.getStatus()).isEqualTo("FAILED");
    }

    @Test
    void 내_생성_내역이_아니면_404이다() {
        when(generationRepository.findByIdAndUserIdForUpdate(6L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cancel(2L, 6L))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.GENERATION_NOT_FOUND));
    }
}
