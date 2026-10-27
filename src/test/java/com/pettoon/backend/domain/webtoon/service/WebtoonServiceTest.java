package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.dto.WebtoonByDateResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonCalendarResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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
    private StorageService storageService;

    @InjectMocks
    private WebtoonService webtoonService;

    @BeforeEach
    void setUp() {
        // 저장소는 fileKey를 임시 주소로 바꿔 준다
        lenient().when(storageService.presignGet(anyString()))
                .thenAnswer(invocation -> "https://signed/" + invocation.getArgument(0));
    }

    @Test
    void 날짜별_조회는_그_날의_만화를_임시_주소와_함께_돌려준다() {
        LocalDate date = LocalDate.of(2026, 10, 28);
        when(webtoonRepository.findByUser_IdAndRecordDate(USER_ID, date))
                .thenReturn(Optional.of(webtoon(10L, date, "오늘 산책", List.of("산책", "한강"))));

        WebtoonByDateResponse response = webtoonService.getByDate(USER_ID, date);

        assertThat(response.webtoon().id()).isEqualTo(10L);
        assertThat(response.webtoon().imageUrl()).isEqualTo("https://signed/w/10/result.png");
        assertThat(response.webtoon().content()).isEqualTo("오늘 산책");
        assertThat(response.webtoon().tags()).containsExactly("산책", "한강");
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
                        webtoon(1L, LocalDate.of(2026, 10, 13), "하루", List.of("행복")),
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
        assertThat(response.days().get(0).thumbnailUrl()).isEqualTo("https://signed/w/1/result.png");
        assertThat(response.days().get(0).content()).isEqualTo("하루");
        assertThat(response.days().get(0).tags()).containsExactly("행복");
        assertThat(response.monthCount()).isEqualTo(6L);
        assertThat(response.totalCount()).isEqualTo(24L);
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
        Webtoon webtoon = webtoon(5L, LocalDate.of(2026, 10, 27), "어제", List.of("산책"));
        when(webtoonRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(webtoon));
        when(webtoonRepository.findAlbumIdsByWebtoonId(5L)).thenReturn(List.of(3L, 7L));
        when(webtoonRepository.countStoriesByWebtoonId(5L)).thenReturn(2L);

        WebtoonDetailResponse response = webtoonService.getDetail(USER_ID, 5L);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.imageUrl()).isEqualTo("https://signed/w/5/result.png");
        assertThat(response.cuts()).containsExactly(
                "https://signed/w/5/cut-1.png", "https://signed/w/5/cut-2.png", "https://signed/w/5/cut-3.png");
        assertThat(response.sourceImageUrls()).containsExactly(
                "https://signed/w/5/src-1.png", "https://signed/w/5/src-2.png", "https://signed/w/5/src-3.png");
        assertThat(response.content()).isEqualTo("어제");
        assertThat(response.tags()).containsExactly("산책");
        assertThat(response.recordDate()).isEqualTo(LocalDate.of(2026, 10, 27));
        assertThat(response.isFavorite()).isTrue();
        assertThat(response.albumIds()).containsExactly(3L, 7L);
        assertThat(response.linkedStoryCount()).isEqualTo(2L);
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

    private Webtoon webtoon(Long id, LocalDate recordDate, String content, List<String> hashtags) {
        WebtoonGeneration generation = BeanUtils.instantiateClass(WebtoonGeneration.class);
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
