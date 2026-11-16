package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.album.repository.AlbumRepository;
import com.pettoon.backend.domain.webtoon.dto.GalleryResponse;
import com.pettoon.backend.domain.webtoon.dto.GalleryScope;
import com.pettoon.backend.domain.webtoon.dto.WebtoonByDateResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonCalendarResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebtoonServiceTest {

    private static final Long USER_ID = 1L;

    @Mock
    private WebtoonRepository webtoonRepository;

    @Mock
    private WebtoonGenerationRepository generationRepository;

    @Mock
    private AlbumRepository albumRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private WebtoonTagNames tagNames;

    @InjectMocks
    private WebtoonService webtoonService;

    @BeforeEach
    void setUp() {
        // 저장소는 fileKey를 임시 주소로 바꿔 준다
        lenient().when(storageService.presignGet(anyString()))
                .thenAnswer(invocation -> "https://signed/" + invocation.getArgument(0));
        // 태그 코드 → 이름 (사용을 멈춘 코드도 포함)
        lenient().when(tagNames.load()).thenReturn(java.util.Map.of("HAPPY", "행복", "MISTAKE", "잘못함"));
    }

    @Test
    void 날짜별_조회는_그_날의_만화를_컷과_임시_주소와_함께_돌려준다() {
        LocalDate date = LocalDate.of(2026, 10, 28);
        when(webtoonRepository.findByUser_IdAndRecordDate(USER_ID, date))
                .thenReturn(Optional.of(webtoon(10L, date, "오늘 산책", List.of("HAPPY", "산책"))));

        WebtoonByDateResponse response = webtoonService.getByDate(USER_ID, date);

        assertThat(response.webtoon().id()).isEqualTo(10L);
        assertThat(response.webtoon().imageUrl()).isEqualTo("https://signed/w/10/result.png");
        // 홈·월별 캘린더는 컷을 따로 그린다
        assertThat(response.webtoon().cuts()).containsExactly(
                "https://signed/w/10/cut-1.png", "https://signed/w/10/cut-2.png", "https://signed/w/10/cut-3.png");
        assertThat(response.webtoon().content()).isEqualTo("오늘 산책");
        assertThat(response.webtoon().tags()).containsExactly("HAPPY", "산책");
        // 공통코드에 없는 값(시험 데이터의 자유 문구)은 그대로 보여 준다
        assertThat(response.webtoon().tagNames()).containsExactly("행복", "산책");
        assertThat(response.webtoon().recordDate()).isEqualTo(date);
    }

    @Test
    void 날짜별_조회에서_만화가_없으면_webtoon이_null이다() {
        LocalDate date = LocalDate.of(2026, 10, 1);
        when(webtoonRepository.findByUser_IdAndRecordDate(USER_ID, date)).thenReturn(Optional.empty());

        WebtoonByDateResponse response = webtoonService.getByDate(USER_ID, date);

        assertThat(response.webtoon()).isNull();
    }

    @Test
    void 캘린더_조회는_만화가_있는_날과_이번_달_전체_개수를_돌려준다() {
        LocalDate from = LocalDate.of(2026, 10, 12);
        LocalDate to = LocalDate.of(2026, 10, 18);
        when(webtoonRepository.findByUser_IdAndRecordDateBetweenOrderByRecordDateAsc(USER_ID, from, to))
                .thenReturn(List.of(
                        webtoon(1L, LocalDate.of(2026, 10, 13), "하루", List.of("MISTAKE")),
                        webtoon(2L, LocalDate.of(2026, 10, 15), "이틀", List.of())
                ));
        // 이번 달은 from이 속한 달 전체(10/1~10/31)
        when(webtoonRepository.countByUser_IdAndRecordDateBetween(
                USER_ID, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31))).thenReturn(6L);
        when(webtoonRepository.countByUser_Id(USER_ID)).thenReturn(24L);

        WebtoonCalendarResponse response = webtoonService.getCalendar(USER_ID, from, to);

        assertThat(response.days()).hasSize(2);
        assertThat(response.days().get(0).date()).isEqualTo(LocalDate.of(2026, 10, 13));
        assertThat(response.days().get(0).webtoonId()).isEqualTo(1L);
        // 캘린더 리스트의 썸네일은 첫 컷이다
        assertThat(response.days().get(0).thumbnailUrl()).isEqualTo("https://signed/w/1/cut-1.png");
        assertThat(response.days().get(0).content()).isEqualTo("하루");
        assertThat(response.days().get(0).tags()).containsExactly("MISTAKE");
        // 사용을 멈춘 태그여도 이름이 나온다
        assertThat(response.days().get(0).tagNames()).containsExactly("잘못함");
        assertThat(response.days().get(1).tagNames()).isEmpty();
        assertThat(response.monthCount()).isEqualTo(6L);
        assertThat(response.totalCount()).isEqualTo(24L);
    }

    @Test
    void 컷_정보가_없으면_캘린더_썸네일은_합성_이미지로_대신한다() {
        LocalDate from = LocalDate.of(2026, 10, 12);
        LocalDate to = LocalDate.of(2026, 10, 18);
        Webtoon noCuts = webtoon(1L, LocalDate.of(2026, 10, 13), "하루", List.of());
        ReflectionTestUtils.setField(noCuts.getGeneration(), "resultCutImageUrls", null);
        when(webtoonRepository.findByUser_IdAndRecordDateBetweenOrderByRecordDateAsc(USER_ID, from, to))
                .thenReturn(List.of(noCuts));

        WebtoonCalendarResponse response = webtoonService.getCalendar(USER_ID, from, to);

        assertThat(response.days().get(0).thumbnailUrl()).isEqualTo("https://signed/w/1/result.png");
    }

    @Test
    void 캘린더_조회는_62일까지_허용한다() {
        LocalDate from = LocalDate.of(2026, 9, 1);
        LocalDate to = from.plusDays(61);

        WebtoonCalendarResponse response = webtoonService.getCalendar(USER_ID, from, to);

        assertThat(response.days()).isEmpty();
    }

    @Test
    void 캘린더_조회에서_끝_날짜가_시작_날짜보다_앞서면_잘못된_입력이다() {
        assertThatThrownBy(() -> webtoonService.getCalendar(
                USER_ID, LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 9)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_INPUT));
        verify(webtoonRepository, never())
                .findByUser_IdAndRecordDateBetweenOrderByRecordDateAsc(any(), any(), any());
    }

    @Test
    void 캘린더_조회에서_기간이_63일이면_잘못된_입력이다() {
        LocalDate from = LocalDate.of(2026, 9, 1);

        assertThatThrownBy(() -> webtoonService.getCalendar(USER_ID, from, from.plusDays(62)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_INPUT));
    }

    @Test
    void 상세_조회는_컷_원본_사진_앨범_연결된_스토리_수를_담는다() {
        Webtoon webtoon = webtoon(5L, LocalDate.of(2026, 10, 27), "어제", List.of("HAPPY"));
        when(webtoonRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(webtoon));
        when(webtoonRepository.findAlbumIdsByWebtoonId(5L)).thenReturn(List.of(3L, 7L));
        when(webtoonRepository.countStoriesByWebtoonId(5L)).thenReturn(2L);
        when(generationRepository.existsByParent_IdAndKind(50L, "REVISION")).thenReturn(true);

        WebtoonDetailResponse response = webtoonService.getDetail(USER_ID, 5L);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.imageUrl()).isEqualTo("https://signed/w/5/result.png");
        assertThat(response.cuts()).containsExactly(
                "https://signed/w/5/cut-1.png", "https://signed/w/5/cut-2.png", "https://signed/w/5/cut-3.png");
        assertThat(response.sourceImageUrls()).containsExactly(
                "https://signed/w/5/src-1.png", "https://signed/w/5/src-2.png", "https://signed/w/5/src-3.png");
        assertThat(response.content()).isEqualTo("어제");
        assertThat(response.tags()).containsExactly("HAPPY");
        assertThat(response.tagNames()).containsExactly("행복");
        assertThat(response.recordDate()).isEqualTo(LocalDate.of(2026, 10, 27));
        assertThat(response.isFavorite()).isTrue();
        assertThat(response.albumIds()).containsExactly(3L, 7L);
        assertThat(response.linkedStoryCount()).isEqualTo(2L);
        assertThat(response.generationId()).isEqualTo(50L);
        assertThat(response.revisionUsed()).isTrue();
    }

    @Test
    void 상세_조회는_수정을_쓰지_않았으면_revisionUsed가_false이다() {
        Webtoon webtoon = webtoon(5L, LocalDate.of(2026, 10, 27), "어제", List.of("HAPPY"));
        when(webtoonRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(webtoon));
        when(generationRepository.existsByParent_IdAndKind(50L, "REVISION")).thenReturn(false);

        WebtoonDetailResponse response = webtoonService.getDetail(USER_ID, 5L);

        assertThat(response.generationId()).isEqualTo(50L);
        assertThat(response.revisionUsed()).isFalse();
    }

    @Test
    void 상세_조회에서_내_만화가_아니거나_없으면_404이다() {
        when(webtoonRepository.findByIdAndUser_Id(99L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> webtoonService.getDetail(USER_ID, 99L))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.WEBTOON_NOT_FOUND));
    }

    @Test
    void 일기_문구를_수정하면_바뀐_상세를_돌려주고_기록_날짜는_그대로다() {
        Webtoon webtoon = webtoon(5L, LocalDate.of(2026, 10, 27), "어제", List.of());
        when(webtoonRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(webtoon));

        WebtoonDetailResponse response = webtoonService.updateContent(USER_ID, 5L, "새 문구");

        assertThat(response.content()).isEqualTo("새 문구");
        assertThat(webtoon.getContent()).isEqualTo("새 문구");
        assertThat(response.recordDate()).isEqualTo(LocalDate.of(2026, 10, 27));
    }

    @Test
    void 일기_문구_수정에서_내_만화가_아니면_404이다() {
        when(webtoonRepository.findByIdAndUser_Id(99L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> webtoonService.updateContent(USER_ID, 99L, "문구"))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.WEBTOON_NOT_FOUND));
    }

    @Test
    void 갤러리_첫_페이지는_size개만_담고_다음_커서와_전체_개수를_돌려준다() {
        // size가 2면 다음 페이지가 있는지 알기 위해 3개를 읽는다
        when(webtoonRepository.findGallery(eq(USER_ID), eq(LocalDate.of(9999, 12, 31)), eq(false), any(Pageable.class)))
                .thenReturn(List.of(
                        webtoon(3L, LocalDate.of(2026, 10, 15), "셋", List.of()),
                        webtoon(2L, LocalDate.of(2026, 10, 10), "둘", List.of("HAPPY")),
                        webtoon(1L, LocalDate.of(2026, 10, 5), "하나", List.of())));
        when(webtoonRepository.countGallery(USER_ID, false)).thenReturn(24L);

        GalleryResponse response = webtoonService.getGallery(USER_ID, GalleryScope.ALL, null, null, 2);

        assertThat(response.items()).extracting("id").containsExactly(3L, 2L);
        assertThat(response.items().get(0).thumbnailUrl()).isEqualTo("https://signed/w/3/result.png");
        assertThat(response.items().get(1).tags()).containsExactly("HAPPY");
        assertThat(response.items().get(1).tagNames()).containsExactly("행복");
        assertThat(response.nextCursor()).isEqualTo("2026-10-10");
        assertThat(response.totalCount()).isEqualTo(24L);

        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(webtoonRepository).findGallery(eq(USER_ID), any(), eq(false), page.capture());
        assertThat(page.getValue().getPageSize()).isEqualTo(3);
    }

    @Test
    void 갤러리는_축소본이_있으면_축소본_주소를_없으면_원본_주소를_돌려준다() {
        Webtoon withThumb = webtoon(2L, LocalDate.of(2026, 10, 10), "둘", List.of());
        ReflectionTestUtils.setField(withThumb, "thumbnailKey", "w/2/result-thumb.jpg");
        Webtoon withoutThumb = webtoon(1L, LocalDate.of(2026, 10, 5), "하나", List.of());
        when(webtoonRepository.findGallery(eq(USER_ID), any(), eq(false), any(Pageable.class)))
                .thenReturn(List.of(withThumb, withoutThumb));
        when(webtoonRepository.countGallery(USER_ID, false)).thenReturn(2L);

        GalleryResponse response = webtoonService.getGallery(USER_ID, GalleryScope.ALL, null, null, 20);

        assertThat(response.items().get(0).thumbnailUrl()).isEqualTo("https://signed/w/2/result-thumb.jpg");
        assertThat(response.items().get(1).thumbnailUrl()).isEqualTo("https://signed/w/1/result.png");
    }


    @Test
    void 갤러리_마지막_페이지는_다음_커서가_null이고_커서와_즐겨찾기_범위를_그대로_쓴다() {
        LocalDate cursor = LocalDate.of(2026, 10, 10);
        when(webtoonRepository.findGallery(eq(USER_ID), eq(cursor), eq(true), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, LocalDate.of(2026, 10, 5), "하나", List.of())));
        when(webtoonRepository.countGallery(USER_ID, true)).thenReturn(1L);

        GalleryResponse response = webtoonService.getGallery(USER_ID, GalleryScope.FAVORITES, null, cursor, 20);

        assertThat(response.items()).hasSize(1);
        assertThat(response.nextCursor()).isNull();
        assertThat(response.totalCount()).isEqualTo(1L);
    }

    @Test
    void 갤러리에서_앨범을_고르면_그_앨범의_만화만_조회한다() {
        when(albumRepository.existsByIdAndUser_Id(3L, USER_ID)).thenReturn(true);
        when(webtoonRepository.findGalleryByAlbum(
                eq(USER_ID), eq(3L), eq(LocalDate.of(9999, 12, 31)), eq(false), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, LocalDate.of(2026, 10, 5), "하나", List.of())));
        when(webtoonRepository.countGalleryByAlbum(USER_ID, 3L, false)).thenReturn(25L);

        GalleryResponse response = webtoonService.getGallery(USER_ID, GalleryScope.ALL, 3L, null, 20);

        assertThat(response.items()).hasSize(1);
        assertThat(response.totalCount()).isEqualTo(25L);
        verify(webtoonRepository, never()).findGallery(any(), any(), anyBoolean(), any());
    }

    @Test
    void 갤러리에서_내_앨범이_아니면_404이고_목록은_조회하지_않는다() {
        when(albumRepository.existsByIdAndUser_Id(99L, USER_ID)).thenReturn(false);

        assertThatThrownBy(() -> webtoonService.getGallery(USER_ID, GalleryScope.ALL, 99L, null, 20))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.ALBUM_NOT_FOUND));
        verify(webtoonRepository, never()).findGalleryByAlbum(any(), any(), any(), anyBoolean(), any());
    }

    @Test
    void 갤러리_size가_1에서_50을_벗어나면_잘못된_입력이다() {
        for (int size : new int[]{0, -1, 51}) {
            assertThatThrownBy(() -> webtoonService.getGallery(USER_ID, GalleryScope.ALL, null, null, size))
                    .isInstanceOfSatisfying(CustomException.class, e ->
                            assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_INPUT));
        }
    }

    @Test
    void 즐겨찾기를_켜고_끈다() {
        Webtoon webtoon = webtoon(5L, LocalDate.of(2026, 10, 27), "어제", List.of());
        ReflectionTestUtils.setField(webtoon, "isFavorite", false);
        when(webtoonRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(webtoon));

        assertThat(webtoonService.setFavorite(USER_ID, 5L, true).isFavorite()).isTrue();
        assertThat(webtoon.isFavorite()).isTrue();
        // 이미 켜져 있어도 같은 결과다
        assertThat(webtoonService.setFavorite(USER_ID, 5L, true).isFavorite()).isTrue();
        assertThat(webtoonService.setFavorite(USER_ID, 5L, false).isFavorite()).isFalse();
    }

    @Test
    void 내_만화가_아니면_즐겨찾기도_404이다() {
        when(webtoonRepository.findByIdAndUser_Id(99L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> webtoonService.setFavorite(USER_ID, 99L, true))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.WEBTOON_NOT_FOUND));
    }

    private Webtoon webtoon(Long id, LocalDate recordDate, String content, List<String> hashtags) {
        WebtoonGeneration generation = BeanUtils.instantiateClass(WebtoonGeneration.class);
        ReflectionTestUtils.setField(generation, "id", 50L);
        ReflectionTestUtils.setField(generation, "resultCutImageUrls", List.of(
                "w/" + id + "/cut-1.png", "w/" + id + "/cut-2.png", "w/" + id + "/cut-3.png"));
        ReflectionTestUtils.setField(generation, "sourceImageUrls", List.of(
                "w/" + id + "/src-1.png", "w/" + id + "/src-2.png", "w/" + id + "/src-3.png"));

        Webtoon webtoon = BeanUtils.instantiateClass(Webtoon.class);
        ReflectionTestUtils.setField(webtoon, "id", id);
        ReflectionTestUtils.setField(webtoon, "generation", generation);
        ReflectionTestUtils.setField(webtoon, "imageUrl", "w/" + id + "/result.png");
        ReflectionTestUtils.setField(webtoon, "content", content);
        ReflectionTestUtils.setField(webtoon, "hashtags", hashtags);
        ReflectionTestUtils.setField(webtoon, "recordDate", recordDate);
        ReflectionTestUtils.setField(webtoon, "isFavorite", true);
        return webtoon;
    }
}
