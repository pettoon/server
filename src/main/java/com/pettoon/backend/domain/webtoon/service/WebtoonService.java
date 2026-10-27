package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.dto.CalendarDayResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonByDateResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonCalendarResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonItemResponse;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WebtoonService {

    /** 캘린더 한 번에 조회할 수 있는 최대 기간(일). 주간·월간 조회에 충분한 값 */
    static final long MAX_CALENDAR_DAYS = 62;

    private final WebtoonRepository webtoonRepository;
    private final StorageService storageService;

    /** C-2. 그 날짜의 내 만화. 없으면 webtoon이 null이다. */
    public WebtoonByDateResponse getByDate(Long userId, LocalDate date) {
        return webtoonRepository.findByUser_IdAndRecordDate(userId, date)
                .map(webtoon -> new WebtoonByDateResponse(toItem(webtoon)))
                .orElseGet(() -> new WebtoonByDateResponse(null));
    }

    /** C-1. from~to(양끝 포함) 사이에 만화가 있는 날과, 이번 달·전체 만화 수 */
    public WebtoonCalendarResponse getCalendar(Long userId, LocalDate from, LocalDate to) {
        validateRange(from, to);

        List<CalendarDayResponse> days = webtoonRepository
                .findByUser_IdAndRecordDateBetweenOrderByRecordDateAsc(userId, from, to)
                .stream()
                .map(this::toCalendarDay)
                .toList();

        LocalDate monthStart = from.with(TemporalAdjusters.firstDayOfMonth());
        LocalDate monthEnd = from.with(TemporalAdjusters.lastDayOfMonth());

        return new WebtoonCalendarResponse(
                days,
                webtoonRepository.countByUser_IdAndRecordDateBetween(userId, monthStart, monthEnd),
                webtoonRepository.countByUser_Id(userId)
        );
    }

    /** F-1. 내 만화 상세. 남의 만화나 없는 만화는 똑같이 404로 응답한다. */
    public WebtoonDetailResponse getDetail(Long userId, Long webtoonId) {
        return toDetail(findMyWebtoon(userId, webtoonId));
    }

    /** F-3. 일기 문구 수정. 기록 날짜는 바꾸지 않는다. */
    @Transactional
    public WebtoonDetailResponse updateContent(Long userId, Long webtoonId, String content) {
        Webtoon webtoon = findMyWebtoon(userId, webtoonId);
        webtoon.updateContent(content);

        return toDetail(webtoon);
    }

    private Webtoon findMyWebtoon(Long userId, Long webtoonId) {
        return webtoonRepository.findByIdAndUser_Id(webtoonId, userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.WEBTOON_NOT_FOUND));
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT, "to는 from보다 같거나 늦어야 합니다.");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_CALENDAR_DAYS) {
            throw new CustomException(
                    CustomErrorCode.INVALID_INPUT,
                    "한 번에 조회할 수 있는 기간은 최대 " + MAX_CALENDAR_DAYS + "일입니다."
            );
        }
    }

    private WebtoonItemResponse toItem(Webtoon webtoon) {
        return new WebtoonItemResponse(
                webtoon.getId(),
                toUrl(webtoon.getImageUrl()),
                webtoon.getContent(),
                tagsOf(webtoon),
                webtoon.getRecordDate()
        );
    }

    private CalendarDayResponse toCalendarDay(Webtoon webtoon) {
        return new CalendarDayResponse(
                webtoon.getRecordDate(),
                webtoon.getId(),
                toUrl(webtoon.getImageUrl()),
                webtoon.getContent(),
                tagsOf(webtoon)
        );
    }

    private WebtoonDetailResponse toDetail(Webtoon webtoon) {
        WebtoonGeneration generation = webtoon.getGeneration();

        return new WebtoonDetailResponse(
                webtoon.getId(),
                toUrl(webtoon.getImageUrl()),
                toUrls(generation.getResultCutImageUrls()),
                webtoon.getContent(),
                tagsOf(webtoon),
                webtoon.getRecordDate(),
                toUrls(generation.getSourceImageUrls()),
                webtoon.isFavorite(),
                webtoonRepository.findAlbumIdsByWebtoonId(webtoon.getId()),
                webtoonRepository.countStoriesByWebtoonId(webtoon.getId())
        );
    }

    private List<String> tagsOf(Webtoon webtoon) {
        return webtoon.getHashtags() == null ? List.of() : List.copyOf(webtoon.getHashtags());
    }

    /** DB에는 fileKey를 저장하므로, 앱에 내려줄 때 읽기용 임시 주소로 바꾼다. */
    private String toUrl(String fileKey) {
        return fileKey == null ? null : storageService.presignGet(fileKey);
    }

    private List<String> toUrls(List<String> fileKeys) {
        return fileKeys == null ? List.of() : fileKeys.stream().map(this::toUrl).toList();
    }
}
