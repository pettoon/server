package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.common.entity.CommonCode;
import com.pettoon.backend.domain.common.repository.CommonCodeRepository;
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
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** D-4 일기 저장. 완성된 생성 건을 그날의 만화로 저장한다. 하루에 만화는 1개라 같은 날짜가 있으면 교체 여부를 확인한다. */
@Service
@RequiredArgsConstructor
@Transactional
public class WebtoonSaveService {

    private static final String TAG_GROUP = "WEBTOON_TAG";

    private final WebtoonGenerationRepository generationRepository;
    private final WebtoonRepository webtoonRepository;
    private final CommonCodeRepository commonCodeRepository;
    private final WebtoonDeletionService deletionService;
    private final StorageService storageService;
    private final ImageThumbnailService thumbnailService;
    private final Clock clock;

    public WebtoonSaveResponse save(Long userId, WebtoonSaveRequest request) {
        // 같은 사용자의 저장 요청을 한 줄로 세운다. (같은 날짜 유니크 제약 위반과 교체 경합 방지)
        generationRepository.findUserForUpdate(userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.INVALID_INPUT));

        WebtoonGeneration generation = generationRepository.findByIdAndUser_Id(request.generationId(), userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.GENERATION_NOT_FOUND));
        if (!WebtoonGeneration.SUCCEEDED.equals(generation.getStatus()) || generation.getResultImageUrl() == null) {
            throw new CustomException(CustomErrorCode.GENERATION_NOT_READY);
        }
        if (webtoonRepository.existsByGeneration_Id(generation.getId())) {
            throw new CustomException(CustomErrorCode.WEBTOON_ALREADY_SAVED);
        }

        Map<String, String> activeTags = activeTagNames(request.tags());
        List<String> tags = validTags(request.tags(), activeTags);
        String content = request.content() == null || request.content().isBlank()
                ? generation.getPrompt()
                : request.content().trim();
        LocalDate recordDate = generation.getRecordDate() != null ? generation.getRecordDate() : LocalDate.now(clock);

        webtoonRepository.findByUser_IdAndRecordDate(userId, recordDate).ifPresent(existing -> {
            if (!Boolean.TRUE.equals(request.replaceExisting())) {
                throw new CustomException(CustomErrorCode.WEBTOON_ALREADY_EXISTS, Map.of(
                        "recordDate", recordDate.toString(),
                        "linkedStoryCount", webtoonRepository.countStoriesByWebtoonId(existing.getId())));
            }
            deletionService.deleteWithStories(existing);
        });

        Webtoon saved = webtoonRepository.save(Webtoon.create(
                generation, generation.getUser(), generation.getResultImageUrl(), content, tags, recordDate));
        // 목록 화면용 축소본. 만들지 못해도 저장은 그대로 성공하고, 그때는 목록에 원본이 나간다.
        saved.updateThumbnail(thumbnailService.createWebtoonThumbnail(saved.getImageUrl()));

        return new WebtoonSaveResponse(saved.getId(), generation.getId(),
                storageService.presignGet(saved.getImageUrl()), saved.getContent(), saved.getHashtags(),
                WebtoonTagNames.namesOf(saved.getHashtags(), activeTags), saved.getRecordDate(), saved.isFavorite());
    }

    /** 사용 중인 태그(WEBTOON_TAG)의 코드 → 이름. 요청에 태그가 없으면 읽지 않는다. */
    private Map<String, String> activeTagNames(List<String> requested) {
        if (requested == null || requested.isEmpty()) {
            return Map.of();
        }
        return commonCodeRepository
                .findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(List.of(TAG_GROUP))
                .stream()
                .collect(Collectors.toMap(CommonCode::getCode, CommonCode::getCodeName, (first, second) -> first));
    }

    /** 공통코드 WEBTOON_TAG의 사용 중인 코드만 허용한다. 중복은 순서를 지켜 한 번만 남긴다. */
    private List<String> validTags(List<String> requested, Map<String, String> allowed) {
        if (requested == null || requested.isEmpty()) {
            return List.of();
        }
        Set<String> tags = new LinkedHashSet<>();
        for (String tag : requested) {
            String trimmed = tag.trim();
            if (!allowed.containsKey(trimmed)) {
                throw new CustomException(CustomErrorCode.INVALID_TAG);
            }
            tags.add(trimmed);
        }
        return List.copyOf(tags);
    }
}
