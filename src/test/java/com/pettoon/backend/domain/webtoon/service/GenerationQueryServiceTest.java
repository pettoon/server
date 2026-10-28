package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.dto.GenerationDetailResponse;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GenerationQueryServiceTest {

    /** 2026-10-28 14:30:30 KST */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-28T05:30:30Z"), ZoneId.of("Asia/Seoul"));
    private static final LocalDateTime REQUESTED_AT = LocalDateTime.of(2026, 10, 28, 14, 30, 0);

    @Mock
    private WebtoonGenerationRepository generationRepository;

    @Mock
    private StorageService storageService;

    private GenerationQueryService service() {
        return new GenerationQueryService(generationRepository, storageService, CLOCK);
    }

    private WebtoonGeneration generation(LocalDateTime aiRequestedAt) {
        WebtoonGeneration generation = WebtoonGeneration.create(mock(User.class), mock(Pet.class), "산책 가요",
                "LINE_ART", List.of("a", "b", "c"), LocalDate.of(2026, 10, 28), aiRequestedAt);
        ReflectionTestUtils.setField(generation, "id", 6L);
        return generation;
    }

    private GenerationDetailResponse detailAt(Clock clock, WebtoonGeneration generation) {
        when(generationRepository.findByIdAndUser_Id(6L, 1L)).thenReturn(Optional.of(generation));
        return new GenerationQueryService(generationRepository, storageService, clock).getDetail(1L, 6L);
    }

    private static Clock secondsAfterRequest(long seconds) {
        return Clock.fixed(Instant.parse("2026-10-28T05:30:00Z").plusSeconds(seconds), ZoneId.of("Asia/Seoul"));
    }

    @Test
    void 성공하면_컷_3장의_임시_주소와_상황_설명을_돌려준다() {
        WebtoonGeneration generation = generation(REQUESTED_AT);
        generation.markSucceeded("dev/webtoon-result/1/6/merged.png",
                List.of("dev/webtoon-result/1/6/cut-1.png", "dev/webtoon-result/1/6/cut-2.png",
                        "dev/webtoon-result/1/6/cut-3.png"));
        when(generationRepository.findByIdAndUser_Id(6L, 1L)).thenReturn(Optional.of(generation));
        when(storageService.presignGet("dev/webtoon-result/1/6/cut-1.png")).thenReturn("https://signed/1");
        when(storageService.presignGet("dev/webtoon-result/1/6/cut-2.png")).thenReturn("https://signed/2");
        when(storageService.presignGet("dev/webtoon-result/1/6/cut-3.png")).thenReturn("https://signed/3");
        when(storageService.presignGet("a")).thenReturn("https://signed/a");
        when(storageService.presignGet("b")).thenReturn("https://signed/b");
        when(storageService.presignGet("c")).thenReturn("https://signed/c");

        GenerationDetailResponse response = service().getDetail(1L, 6L);

        assertThat(response.generationId()).isEqualTo(6L);
        assertThat(response.status()).isEqualTo("SUCCEEDED");
        assertThat(response.stage()).isNull();
        assertThat(response.prompt()).isEqualTo("산책 가요");
        assertThat(response.cuts()).containsExactly("https://signed/1", "https://signed/2", "https://signed/3");
        assertThat(response.errorMessage()).isNull();
        // 저장 전 수정의 이미지 선택 화면용 원본 사진
        assertThat(response.sourceImageUrls()).containsExactly("https://signed/a", "https://signed/b", "https://signed/c");
    }

    @Test
    void 처리_중이거나_실패한_건과_수정_건에는_원본_사진을_내리지_않는다() {
        assertThat(detailAt(secondsAfterRequest(2), generation(REQUESTED_AT)).sourceImageUrls()).isEmpty();

        WebtoonGeneration failed = generation(REQUESTED_AT);
        failed.markFailed("실패");
        when(generationRepository.findByIdAndUser_Id(6L, 1L)).thenReturn(Optional.of(failed));
        assertThat(service().getDetail(1L, 6L).sourceImageUrls()).isEmpty();
    }

    @Test
    void 만화를_지워_파일_참조가_비워졌으면_원본_사진은_빈_목록이다() {
        WebtoonGeneration generation = generation(REQUESTED_AT);
        generation.markSucceeded("m.png", List.of("1.png", "2.png", "3.png"));
        ReflectionTestUtils.setField(generation, "sourceImageUrls", List.of());
        when(generationRepository.findByIdAndUser_Id(6L, 1L)).thenReturn(Optional.of(generation));
        when(storageService.presignGet(org.mockito.ArgumentMatchers.anyString())).thenReturn("https://signed");

        assertThat(service().getDetail(1L, 6L).sourceImageUrls()).isEmpty();
    }

    @Test
    void 처리_중이면_컷은_비고_경과_시간으로_진행_단계를_추정한다() {
        assertThat(detailAt(secondsAfterRequest(2), generation(REQUESTED_AT)).stage()).isEqualTo("FACE_ANALYZED");
        assertThat(detailAt(secondsAfterRequest(5), generation(REQUESTED_AT)).stage()).isEqualTo("GENERATING");
        assertThat(detailAt(secondsAfterRequest(17), generation(REQUESTED_AT)).stage()).isEqualTo("GENERATING");
        GenerationDetailResponse late = detailAt(secondsAfterRequest(18), generation(REQUESTED_AT));
        assertThat(late.stage()).isEqualTo("ALMOST_DONE");
        assertThat(late.status()).isEqualTo("PROCESSING");
        assertThat(late.cuts()).isEmpty();
    }

    @Test
    void AI_호출_시각이_없으면_첫_단계로_본다() {
        assertThat(detailAt(CLOCK, generation(null)).stage()).isEqualTo("FACE_ANALYZED");
    }

    @Test
    void 실패하면_오류_문구만_돌려주고_단계와_컷은_없다() {
        WebtoonGeneration generation = generation(REQUESTED_AT);
        generation.markFailed("만화를 만들지 못했어요. 잠시 후 다시 시도해주세요.");
        when(generationRepository.findByIdAndUser_Id(6L, 1L)).thenReturn(Optional.of(generation));

        GenerationDetailResponse response = service().getDetail(1L, 6L);

        assertThat(response.status()).isEqualTo("FAILED");
        assertThat(response.stage()).isNull();
        assertThat(response.cuts()).isEmpty();
        assertThat(response.errorMessage()).isEqualTo("만화를 만들지 못했어요. 잠시 후 다시 시도해주세요.");
    }

    @Test
    void 처음_생성_건은_수정_정보가_없다() {
        GenerationDetailResponse response = detailAt(CLOCK, generation(REQUESTED_AT));

        assertThat(response.kind()).isEqualTo("CREATE");
        assertThat(response.parentGenerationId()).isNull();
        assertThat(response.targetCut()).isNull();
        assertThat(response.beforeCut()).isNull();
    }

    /** 원래 건(id 6, 컷 p1~p3)과 컷 2를 고친 수정 건(id 55, 컷 p1, r2, p3) */
    private WebtoonGeneration succeededRevision() {
        WebtoonGeneration parent = generation(REQUESTED_AT);
        parent.markSucceeded("p-merged.png", List.of("p1.png", "p2.png", "p3.png"));
        WebtoonGeneration revision = WebtoonGeneration.createRevision(parent, 2, "창밖을 봐요", REQUESTED_AT);
        ReflectionTestUtils.setField(revision, "id", 55L);
        revision.markSucceeded("r-merged.png", List.of("p1.png", "r2.png", "p3.png"));
        when(generationRepository.findByIdAndUser_Id(55L, 1L)).thenReturn(Optional.of(revision));
        return revision;
    }

    @Test
    void 수정_건은_원래_건과_고친_컷과_수정_전_컷을_돌려준다() {
        succeededRevision();
        when(storageService.presignGet(org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(invocation -> "https://signed/" + invocation.getArgument(0));

        GenerationDetailResponse response = service().getDetail(1L, 55L);

        assertThat(response.kind()).isEqualTo("REVISION");
        assertThat(response.parentGenerationId()).isEqualTo(6L);
        assertThat(response.targetCut()).isEqualTo(2);
        assertThat(response.cuts()).containsExactly("https://signed/p1.png", "https://signed/r2.png", "https://signed/p3.png");
        assertThat(response.beforeCut()).isEqualTo("https://signed/p2.png");
        assertThat(response.sourceImageUrls()).isEmpty();
    }

    @Test
    void 수정_후를_적용한_뒤에는_수정_전_컷이_없다() {
        WebtoonGeneration revision = succeededRevision();
        // E-2 AFTER: 원래 건이 수정본 파일을 가리키고 옛 컷 파일은 지워진다
        ReflectionTestUtils.setField(revision.getParent(), "resultCutImageUrls", List.of("p1.png", "r2.png", "p3.png"));
        when(storageService.presignGet(org.mockito.ArgumentMatchers.anyString())).thenReturn("https://signed");

        assertThat(service().getDetail(1L, 55L).beforeCut()).isNull();
    }

    @Test
    void 내_생성_내역이_아니면_404이다() {
        when(generationRepository.findByIdAndUser_Id(6L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().getDetail(2L, 6L))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.GENERATION_NOT_FOUND));
    }
}
