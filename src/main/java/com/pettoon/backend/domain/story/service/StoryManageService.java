package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.file.dto.FilePurpose;
import com.pettoon.backend.domain.file.service.FileService;
import com.pettoon.backend.domain.story.dto.StoryBulkDeleteResponse;
import com.pettoon.backend.domain.story.dto.StoryCreateRequest;
import com.pettoon.backend.domain.story.dto.StoryCreateResponse;
import com.pettoon.backend.domain.story.dto.StoryDetailResponse;
import com.pettoon.backend.domain.story.dto.StoryUpdateRequest;
import com.pettoon.backend.domain.story.dto.StoryUpdateResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.dto.UserStoryItemResponse;
import com.pettoon.backend.domain.user.dto.UserStoryListResponse;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.AfterCommitStorageCleaner;
import com.pettoon.backend.global.storage.StorageService;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 스토리 관리: 작성(I-1), 내 스토리 목록(J-2), 상세(H-10), 수정·삭제(I-2).
 * 피드·좋아요·댓글은 다른 서비스가 맡는다. 지금 조회는 내 스토리만 대상이다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class StoryManageService {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 50;

    /** 지금은 최신순만 있다. 다른 정렬은 디자인에서 정해지면 추가한다. */
    public static final String SORT_LATEST = "LATEST";

    private final StoryRepository storyRepository;
    private final WebtoonRepository webtoonRepository;
    private final FileService fileService;
    private final StorageService storageService;
    private final StoryDeletionService storyDeletionService;
    private final AfterCommitStorageCleaner storageCleaner;

    public StoryCreateResponse create(Long userId, StoryCreateRequest request) {
        Webtoon webtoon = findMyWebtoon(userId, request.webtoonId());
        String visibility = request.visibility() == null || request.visibility().isBlank()
                ? Story.PUBLIC
                : requireVisibility(request.visibility());
        List<String> keys = requireOriginalKeys(userId, request.originalImageKeys());

        Story story = storyRepository.save(
                Story.create(webtoon.getUser(), webtoon, keys, normalizeContent(request.content()), visibility));

        return new StoryCreateResponse(story.getId(), webtoon.getId(), storageService.presignGet(webtoon.getImageUrl()),
                story.getVisibility(), format(story.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public UserStoryListResponse getMyStories(Long userId, String sort, Long cursor, Integer size) {
        if (sort != null && !sort.isBlank() && !SORT_LATEST.equals(sort)) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT, "지원하지 않는 정렬입니다. (LATEST)");
        }
        int pageSize = size == null ? DEFAULT_PAGE_SIZE : size;
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT, "size는 1~" + MAX_PAGE_SIZE + "이어야 합니다.");
        }

        // 다음 페이지가 있는지 알려고 하나를 더 읽는다.
        PageRequest page = PageRequest.of(0, pageSize + 1);
        List<Story> found = cursor == null
                ? storyRepository.findByUser_IdOrderByIdDesc(userId, page)
                : storyRepository.findByUser_IdAndIdLessThanOrderByIdDesc(userId, cursor, page);

        boolean hasNext = found.size() > pageSize;
        List<Story> stories = hasNext ? found.subList(0, pageSize) : found;
        List<UserStoryItemResponse> items = stories.stream()
                .map(story -> new UserStoryItemResponse(story.getId(),
                        storageService.presignGet(story.getWebtoon().getImageUrl()), story.getVisibility(),
                        format(story.getCreatedAt())))
                .toList();

        return new UserStoryListResponse(items, hasNext, hasNext ? stories.get(stories.size() - 1).getId() : null,
                storyRepository.countByUser_Id(userId));
    }

    @Transactional(readOnly = true)
    public StoryDetailResponse getDetail(Long userId, Long storyId) {
        Story story = findMyStory(userId, storyId);

        return new StoryDetailResponse(story.getId(), story.getWebtoon().getId(),
                storageService.presignGet(story.getWebtoon().getImageUrl()), presign(story.getSourceImageUrls()),
                story.getContent(), story.getVisibility(), format(story.getCreatedAt()), format(story.getUpdatedAt()));
    }

    public StoryUpdateResponse update(Long userId, Long storyId, StoryUpdateRequest request) {
        Story story = findMyStory(userId, storyId);

        if (request.webtoonId() != null) {
            story.changeWebtoon(findMyWebtoon(userId, request.webtoonId()));
        }
        if (request.originalImageKeys() != null) {
            List<String> newKeys = requireOriginalKeys(userId, request.originalImageKeys());
            List<String> removed = new ArrayList<>(story.getSourceImageUrls());
            removed.removeAll(newKeys);
            story.changeOriginalImages(newKeys);
            storageCleaner.deleteAfterCommit(removed);   // 빠진 사진은 커밋 뒤에 지운다
        }
        if (request.content() != null) {
            story.changeContent(normalizeContent(request.content()));
        }
        if (request.visibility() != null) {
            story.changeVisibility(requireVisibility(request.visibility()));
        }

        // 수정 일시(updatedAt)가 응답에 반영되도록 바로 반영한다.
        Story saved = storyRepository.saveAndFlush(story);
        return new StoryUpdateResponse(saved.getId(), saved.getWebtoon().getId(),
                storageService.presignGet(saved.getWebtoon().getImageUrl()), presign(saved.getSourceImageUrls()),
                saved.getContent(), saved.getVisibility(), format(saved.getUpdatedAt()));
    }

    /** 스토리와 딸린 댓글·답글·좋아요를 지우고 원본 사진 파일도 정리한다. */
    public void delete(Long userId, Long storyId) {
        storyDeletionService.deleteStories(List.of(findMyStory(userId, storyId)));
    }

    /** 선택한 스토리를 한꺼번에 지운다. 하나라도 내 스토리가 아니면 아무것도 지우지 않고 404이다. */
    public StoryBulkDeleteResponse deleteMany(Long userId, List<Long> storyIds) {
        Set<Long> requested = new LinkedHashSet<>(storyIds);
        List<Story> stories = storyRepository.findByIdInAndUser_Id(requested, userId);
        if (stories.size() != requested.size()) {
            throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
        }
        return new StoryBulkDeleteResponse(storyDeletionService.deleteStories(stories));
    }

    private Story findMyStory(Long userId, Long storyId) {
        return storyRepository.findByIdAndUser_Id(storyId, userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.STORY_NOT_FOUND));
    }

    private Webtoon findMyWebtoon(Long userId, Long webtoonId) {
        return webtoonRepository.findByIdAndUser_Id(webtoonId, userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.WEBTOON_NOT_FOUND));
    }

    private String requireVisibility(String visibility) {
        if (!Story.PUBLIC.equals(visibility) && !Story.FRIENDS.equals(visibility)) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT, "공개 범위는 PUBLIC 또는 FRIENDS여야 합니다.");
        }
        return visibility;
    }

    /** 앞뒤 공백을 지우고, 비었으면 null로 저장한다. */
    private String normalizeContent(String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        return content.trim();
    }

    /** 내 폴더의 STORY_ORIGINAL 키만 허용하고, 실제로 올라간 파일인지 확인한다. 중복은 400. */
    private List<String> requireOriginalKeys(Long userId, List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return List.of();
        }
        if (new HashSet<>(keys).size() != keys.size()) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT, "같은 원본 사진을 두 번 보낼 수 없습니다.");
        }
        for (String key : keys) {
            fileService.requireOwnedKey(userId, FilePurpose.STORY_ORIGINAL, key);
            if (!storageService.exists(key)) {
                throw new CustomException(CustomErrorCode.INVALID_FILE_KEY, "업로드되지 않은 사진이 있어요.");
            }
        }
        return List.copyOf(keys);
    }

    private List<String> presign(List<String> keys) {
        return keys.stream().map(storageService::presignGet).toList();
    }

    /** 초 단위까지 항상 표시한다. (LocalDateTime.toString은 초가 0이면 생략함) */
    private static String format(LocalDateTime time) {
        return time == null ? null : time.truncatedTo(ChronoUnit.SECONDS).format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
}
