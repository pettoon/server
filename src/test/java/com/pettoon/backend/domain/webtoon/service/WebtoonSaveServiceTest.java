package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.common.entity.CommonCode;
import com.pettoon.backend.domain.common.repository.CommonCodeRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.dto.WebtoonSaveRequest;
import com.pettoon.backend.domain.webtoon.dto.WebtoonSaveResponse;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.image.ImageThumbnailService;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebtoonSaveServiceTest {

    private static final Long USER_ID = 1L;
    private static final LocalDate OCT_28 = LocalDate.of(2026, 10, 28);
    private static final String MERGED = "dev/webtoon-result/1/6/merged.png";

    @Mock private WebtoonGenerationRepository generationRepository;
    @Mock private WebtoonRepository webtoonRepository;
    @Mock private CommonCodeRepository commonCodeRepository;
    @Mock private WebtoonDeletionService deletionService;
    @Mock private StorageService storageService;
    @Mock private ImageThumbnailService thumbnailService;

    private WebtoonSaveService service;
    private User user;

    @BeforeEach
    void setUp() {
        user = mock(User.class);
        Clock clock = Clock.fixed(Instant.parse("2026-10-28T05:30:00Z"), ZoneId.of("Asia/Seoul"));
        service = new WebtoonSaveService(generationRepository, webtoonRepository, commonCodeRepository,
                deletionService, storageService, thumbnailService, clock);
    }

    private WebtoonGeneration succeededGeneration(LocalDate recordDate) {
        WebtoonGeneration generation = WebtoonGeneration.create(user, mock(Pet.class), "산책 가고 싶어요", "LINE_ART",
                List.of("a", "b", "c"), recordDate, LocalDateTime.of(2026, 10, 28, 14, 30));
        ReflectionTestUtils.setField(generation, "id", 6L);
        generation.markSucceeded(MERGED, List.of("c1", "c2", "c3"));
        return generation;
    }

    private void stubOwnedGeneration(WebtoonGeneration generation) {
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(Optional.of(user));
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(generation));
    }

    private void stubSave() {
        when(webtoonRepository.save(any(Webtoon.class))).thenAnswer(invocation -> {
            Webtoon saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 31L);
            return saved;
        });
        when(storageService.presignGet(MERGED)).thenReturn("https://signed/merged");
    }

    private static CommonCode tag(String code, String name) {
        CommonCode commonCode = mock(CommonCode.class);
        when(commonCode.getCode()).thenReturn(code);
        lenient().when(commonCode.getCodeName()).thenReturn(name);
        return commonCode;
    }

    private static void assertCode(Runnable action, CustomErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(CustomException.class, e ->
                assertThat(e.getCustomErrorCode()).isEqualTo(code));
    }

    @Test
    void 저장하면_생성_건의_날짜와_합성_이미지로_만화를_만들고_글은_상황_설명을_쓴다() {
        stubOwnedGeneration(succeededGeneration(OCT_28));
        stubSave();

        WebtoonSaveResponse response = service.save(USER_ID, new WebtoonSaveRequest(6L, null, null, null));

        assertThat(response.id()).isEqualTo(31L);
        assertThat(response.generationId()).isEqualTo(6L);
        assertThat(response.imageUrl()).isEqualTo("https://signed/merged");
        assertThat(response.content()).isEqualTo("산책 가고 싶어요");
        assertThat(response.hashtags()).isEmpty();
        assertThat(response.recordDate()).isEqualTo(OCT_28);
        assertThat(response.isFavorite()).isFalse();

        ArgumentCaptor<Webtoon> saved = ArgumentCaptor.forClass(Webtoon.class);
        verify(webtoonRepository).save(saved.capture());
        assertThat(saved.getValue().getImageUrl()).isEqualTo(MERGED);
        assertThat(saved.getValue().getUser()).isSameAs(user);
        verifyNoInteractions(deletionService);
    }

    @Test
    void 저장하면_합성_이미지의_축소본을_만들어_키를_함께_저장한다() {
        stubOwnedGeneration(succeededGeneration(OCT_28));
        stubSave();
        when(thumbnailService.createWebtoonThumbnail(MERGED)).thenReturn("dev/webtoon-result/1/6/merged-thumb.jpg");

        WebtoonSaveResponse response = service.save(USER_ID, new WebtoonSaveRequest(6L, null, null, null));

        ArgumentCaptor<Webtoon> saved = ArgumentCaptor.forClass(Webtoon.class);
        verify(webtoonRepository).save(saved.capture());
        assertThat(saved.getValue().getThumbnailKey()).isEqualTo("dev/webtoon-result/1/6/merged-thumb.jpg");
        // 저장 응답은 원본 그대로 (축소본은 목록용)
        assertThat(response.imageUrl()).isEqualTo("https://signed/merged");
    }

    @Test
    void 축소본을_만들지_못해도_저장은_성공하고_축소본_키만_비어_있다() {
        stubOwnedGeneration(succeededGeneration(OCT_28));
        stubSave();
        when(thumbnailService.createWebtoonThumbnail(MERGED)).thenReturn(null);

        WebtoonSaveResponse response = service.save(USER_ID, new WebtoonSaveRequest(6L, null, null, null));

        assertThat(response.id()).isEqualTo(31L);
        ArgumentCaptor<Webtoon> saved = ArgumentCaptor.forClass(Webtoon.class);
        verify(webtoonRepository).save(saved.capture());
        assertThat(saved.getValue().getThumbnailKey()).isNull();
    }

    @Test
    void 글을_보내면_앞뒤_공백을_지워_쓰고_태그는_중복을_없애고_순서를_지킨다() {
        stubOwnedGeneration(succeededGeneration(OCT_28));
        stubSave();
        // when() 안에서 만들면 스텁이 겹친다
        List<CommonCode> tags = List.of(tag("HAPPY", "행복"), tag("CALM", "평온"), tag("SLEEPY", "졸림"));
        when(commonCodeRepository.findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(List.of("WEBTOON_TAG")))
                .thenReturn(tags);

        WebtoonSaveResponse response = service.save(USER_ID,
                new WebtoonSaveRequest(6L, "  오늘은 행복  ", List.of("CALM", " HAPPY", "CALM"), false));

        assertThat(response.content()).isEqualTo("오늘은 행복");
        assertThat(response.hashtags()).containsExactly("CALM", "HAPPY");
        assertThat(response.hashtagNames()).containsExactly("평온", "행복");
    }

    @Test
    void 공통코드에_없는_태그가_있으면_400이고_저장하지_않는다() {
        stubOwnedGeneration(succeededGeneration(OCT_28));
        List<CommonCode> tags = List.of(tag("HAPPY", "행복"));
        when(commonCodeRepository.findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(List.of("WEBTOON_TAG")))
                .thenReturn(tags);

        assertCode(() -> service.save(USER_ID, new WebtoonSaveRequest(6L, null, List.of("HAPPY", "NOPE"), null)),
                CustomErrorCode.INVALID_TAG);

        verify(webtoonRepository, never()).save(any());
    }

    @Test
    void 내_생성_건이_아니면_404이다() {
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(Optional.of(user));
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.empty());

        assertCode(() -> service.save(USER_ID, new WebtoonSaveRequest(6L, null, null, null)),
                CustomErrorCode.GENERATION_NOT_FOUND);
    }

    @Test
    void 완성되지_않았거나_실패한_생성_건은_409이다() {
        WebtoonGeneration processing = WebtoonGeneration.create(user, mock(Pet.class), null, "LINE_ART",
                List.of("a", "b", "c"), OCT_28, LocalDateTime.of(2026, 10, 28, 14, 30));
        WebtoonGeneration failed = succeededGeneration(OCT_28);
        failed.markFailed("실패");
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(Optional.of(user));
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID))
                .thenReturn(Optional.of(processing), Optional.of(failed));

        for (int i = 0; i < 2; i++) {
            assertCode(() -> service.save(USER_ID, new WebtoonSaveRequest(6L, null, null, null)),
                    CustomErrorCode.GENERATION_NOT_READY);
        }
        verify(webtoonRepository, never()).save(any());
    }

    @Test
    void 이미_저장한_생성_건은_409이다() {
        stubOwnedGeneration(succeededGeneration(OCT_28));
        when(webtoonRepository.existsByGeneration_Id(6L)).thenReturn(true);

        assertCode(() -> service.save(USER_ID, new WebtoonSaveRequest(6L, null, null, null)),
                CustomErrorCode.WEBTOON_ALREADY_SAVED);
    }

    @Test
    void 같은_날짜의_만화가_있으면_409와_연결된_스토리_수를_알리고_지우지_않는다() {
        stubOwnedGeneration(succeededGeneration(OCT_28));
        Webtoon existing = mock(Webtoon.class);
        when(existing.getId()).thenReturn(20L);
        when(webtoonRepository.findByUser_IdAndRecordDate(USER_ID, OCT_28)).thenReturn(Optional.of(existing));
        when(webtoonRepository.countStoriesByWebtoonId(20L)).thenReturn(2L);

        assertThatThrownBy(() -> service.save(USER_ID, new WebtoonSaveRequest(6L, null, null, null)))
                .isInstanceOfSatisfying(CustomException.class, e -> {
                    assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.WEBTOON_ALREADY_EXISTS);
                    assertThat(e.getData()).isEqualTo(Map.of("recordDate", "2026-10-28", "linkedStoryCount", 2L));
                });

        verifyNoInteractions(deletionService);
        verify(webtoonRepository, never()).save(any());
    }

    @Test
    void 교체를_요청하면_기존_만화를_스토리와_함께_지운_뒤_저장한다() {
        stubOwnedGeneration(succeededGeneration(OCT_28));
        stubSave();
        Webtoon existing = mock(Webtoon.class);
        when(webtoonRepository.findByUser_IdAndRecordDate(USER_ID, OCT_28)).thenReturn(Optional.of(existing));

        WebtoonSaveResponse response = service.save(USER_ID, new WebtoonSaveRequest(6L, null, null, true));

        assertThat(response.id()).isEqualTo(31L);
        var order = inOrder(deletionService, webtoonRepository);
        order.verify(deletionService).deleteWithStories(existing);
        order.verify(webtoonRepository).save(any(Webtoon.class));
    }

    @Test
    void 생성_건에_날짜가_없으면_오늘_한국_날짜로_저장한다() {
        stubOwnedGeneration(succeededGeneration(null));
        stubSave();

        WebtoonSaveResponse response = service.save(USER_ID, new WebtoonSaveRequest(6L, null, null, null));

        assertThat(response.recordDate()).isEqualTo(OCT_28);
        verify(webtoonRepository).findByUser_IdAndRecordDate(USER_ID, OCT_28);
    }
}
