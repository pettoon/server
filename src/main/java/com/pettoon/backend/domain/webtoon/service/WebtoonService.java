package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.album.repository.AlbumRepository;
import com.pettoon.backend.domain.webtoon.dto.CalendarDayResponse;
import com.pettoon.backend.domain.webtoon.dto.FavoriteResponse;
import com.pettoon.backend.domain.webtoon.dto.GalleryItemResponse;
import com.pettoon.backend.domain.webtoon.dto.GalleryResponse;
import com.pettoon.backend.domain.webtoon.dto.GalleryScope;
import com.pettoon.backend.domain.webtoon.dto.WebtoonByDateResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonCalendarResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonItemResponse;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.ThumbnailKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WebtoonService {

    /** 캘린더 한 번에 조회할 수 있는 최대 기간(일). 주간·월간 조회에 충분한 값 */
    static final long MAX_CALENDAR_DAYS = 62;

    /** 갤러리 한 번에 조회할 수 있는 최대 개수 */
    static final int MAX_GALLERY_SIZE = 50;

    /** 커서가 없을 때 쓰는 값. 어떤 기록 날짜보다도 늦다. */
    static final LocalDate NO_CURSOR = LocalDate.of(9999, 12, 31);

    private final WebtoonRepository webtoonRepository;
    private final WebtoonGenerationRepository generationRepository;
    private final AlbumRepository albumRepository;
    private final StorageService storageService;
    private final WebtoonTagNames tagNames;

    /** C-2. 그 날짜의 내 만화. 없으면 webtoon이 null이다. */
    public WebtoonByDateResponse getByDate(Long userId, LocalDate date) {
        return webtoonRepository.findByUser_IdAndRecordDate(userId, date)
                .map(webtoon -> new WebtoonByDateResponse(toItem(webtoon, tagNames.load())))
                .orElseGet(() -> new WebtoonByDateResponse(null));
    }

    /** C-1. from~to(양끝 포함) 사이에 만화가 있는 날과, 이번 달·전체 만화 수 */
    public WebtoonCalendarResponse getCalendar(Long userId, LocalDate from, LocalDate to) {
        validateRange(from, to);

        Map<String, String> names = tagNames.load();
        List<CalendarDayResponse> days = webtoonRepository
                .findByUser_IdAndRecordDateBetweenOrderByRecordDateAsc(userId, from, to)
                .stream()
                .map(webtoon -> toCalendarDay(webtoon, names))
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

    /** F-2. 즐겨찾기 켜기·끄기. 이미 그 상태여도 같은 결과를 돌려준다. */
    @Transactional
    public FavoriteResponse setFavorite(Long userId, Long webtoonId, boolean favorite) {
        Webtoon webtoon = findMyWebtoon(userId, webtoonId);
        webtoon.changeFavorite(favorite);

        return new FavoriteResponse(webtoon.isFavorite());
    }

    /**
     * G-1. 갤러리 목록. 최신 날짜 순이고, cursor보다 이전 날짜부터 size개를 돌려준다.
     * 날짜는 사용자당 하나뿐이라 마지막 항목의 기록 날짜를 다음 커서로 쓴다.
     */
    public GalleryResponse getGallery(
            Long userId, GalleryScope scope, Long albumId, LocalDate cursor, int size
    ) {
        if (size < 1 || size > MAX_GALLERY_SIZE) {
            throw new CustomException(
                    CustomErrorCode.INVALID_INPUT,
                    "size는 1 이상 " + MAX_GALLERY_SIZE + " 이하여야 합니다."
            );
        }
        if (albumId != null && !albumRepository.existsByIdAndUser_Id(albumId, userId)) {
            throw new CustomException(CustomErrorCode.ALBUM_NOT_FOUND);
        }

        boolean favoriteOnly = scope == GalleryScope.FAVORITES;
        LocalDate before = cursor == null ? NO_CURSOR : cursor;
        // 다음 페이지가 있는지 알기 위해 하나 더 읽는다
        Pageable page = PageRequest.of(0, size + 1);

        List<Webtoon> rows = albumId == null
                ? webtoonRepository.findGallery(userId, before, favoriteOnly, page)
                : webtoonRepository.findGalleryByAlbum(userId, albumId, before, favoriteOnly, page);

        boolean hasNext = rows.size() > size;
        List<Webtoon> pageRows = hasNext ? rows.subList(0, size) : rows;

        long totalCount = albumId == null
                ? webtoonRepository.countGallery(userId, favoriteOnly)
                : webtoonRepository.countGalleryByAlbum(userId, albumId, favoriteOnly);

        Map<String, String> names = tagNames.load();
        return new GalleryResponse(
                pageRows.stream().map(webtoon -> toGalleryItem(webtoon, names)).toList(),
                hasNext ? pageRows.get(pageRows.size() - 1).getRecordDate().toString() : null,
                totalCount
        );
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

    private WebtoonItemResponse toItem(Webtoon webtoon, Map<String, String> names) {
        WebtoonGeneration generation = webtoon.getGeneration();
        List<String> tags = tagsOf(webtoon);

        return new WebtoonItemResponse(
                webtoon.getId(),
                toUrl(webtoon.getImageUrl()),
                generation == null ? List.of() : toUrls(generation.getResultCutImageUrls()),
                webtoon.getContent(),
                tags,
                WebtoonTagNames.namesOf(tags, names),
                webtoon.getRecordDate()
        );
    }

    private GalleryItemResponse toGalleryItem(Webtoon webtoon, Map<String, String> names) {
        List<String> tags = tagsOf(webtoon);

        return new GalleryItemResponse(
                webtoon.getId(),
                toUrl(ThumbnailKeys.display(webtoon.getImageUrl(), webtoon.getThumbnailKey())),
                webtoon.getRecordDate(),
                tags,
                WebtoonTagNames.namesOf(tags, names),
                webtoon.isFavorite()
        );
    }

    private CalendarDayResponse toCalendarDay(Webtoon webtoon, Map<String, String> names) {
        List<String> tags = tagsOf(webtoon);

        return new CalendarDayResponse(
                webtoon.getRecordDate(),
                webtoon.getId(),
                toUrl(firstCutOrImage(webtoon)),
                webtoon.getContent(),
                tags,
                WebtoonTagNames.namesOf(tags, names)
        );
    }

    /**
     * 캘린더 리스트의 썸네일은 첫 컷 하나다(2026-10-28 결정). 컷 정보가 없으면 합성 이미지로 대신한다.
     * 갤러리(G-1)는 최종 디자인이 나올 때까지 합성 이미지를 쓰되, 축소본이 있으면 축소본을 내려준다.
     */
    private String firstCutOrImage(Webtoon webtoon) {
        WebtoonGeneration generation = webtoon.getGeneration();
        List<String> cuts = generation == null ? null : generation.getResultCutImageUrls();
        return cuts == null || cuts.isEmpty() ? webtoon.getImageUrl() : cuts.get(0);
    }

    private WebtoonDetailResponse toDetail(Webtoon webtoon) {
        WebtoonGeneration generation = webtoon.getGeneration();
        List<String> tags = tagsOf(webtoon);

        return new WebtoonDetailResponse(
                webtoon.getId(),
                toUrl(webtoon.getImageUrl()),
                toUrls(generation.getResultCutImageUrls()),
                webtoon.getContent(),
                tags,
                WebtoonTagNames.namesOf(tags, tagNames.load()),
                webtoon.getRecordDate(),
                toUrls(generation.getSourceImageUrls()),
                webtoon.isFavorite(),
                webtoonRepository.findAlbumIdsByWebtoonId(webtoon.getId()),
                webtoonRepository.countStoriesByWebtoonId(webtoon.getId()),
                generation.getId(),
                generationRepository.existsByParent_IdAndKind(generation.getId(), WebtoonGeneration.KIND_REVISION)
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
