package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.story.dto.StoryListItemResponse;
import com.pettoon.backend.domain.story.dto.StoryListResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.repository.StoryCommentRepository;
import com.pettoon.backend.domain.story.repository.StoryCount;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 커뮤니티 피드(H-1). 전체 탭은 전체 공개 스토리, 친구 탭은 내가 팔로우하는 사용자의 스토리(전체 공개와 친구 공개)이다.
 * 최신순이고 커서는 마지막 스토리 ID이다. 좋아요 수·댓글 수·내 좋아요 여부는 한 페이지 분을 묶어서 센다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StoryFeedService {

    static final int DEFAULT_PAGE_SIZE = 10;
    static final int MAX_PAGE_SIZE = 50;

    private final StoryRepository storyRepository;
    private final StoryLikeRepository storyLikeRepository;
    private final StoryCommentRepository storyCommentRepository;
    private final StorageService storageService;

    public StoryListResponse getPublicFeed(Long userId, Long cursor, Integer size) {
        int pageSize = pageSize(size);
        return build(userId, pageSize,
                storyRepository.findPublicFeed(startOf(cursor), PageRequest.of(0, pageSize + 1)));
    }

    public StoryListResponse getFriendFeed(Long userId, Long cursor, Integer size) {
        int pageSize = pageSize(size);
        return build(userId, pageSize,
                storyRepository.findFriendFeed(userId, startOf(cursor), PageRequest.of(0, pageSize + 1)));
    }

    private int pageSize(Integer size) {
        int pageSize = size == null ? DEFAULT_PAGE_SIZE : size;
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT, "size는 1~" + MAX_PAGE_SIZE + "이어야 합니다.");
        }
        return pageSize;
    }

    private static Long startOf(Long cursor) {
        return cursor == null ? Long.MAX_VALUE : cursor;
    }

    private StoryListResponse build(Long userId, int pageSize, List<Story> found) {
        boolean hasNext = found.size() > pageSize;
        List<Story> stories = hasNext ? found.subList(0, pageSize) : found;
        if (stories.isEmpty()) {
            return new StoryListResponse(List.of(), false, null);
        }

        List<Long> storyIds = stories.stream().map(Story::getId).toList();
        Set<Long> authorIds = new HashSet<>();
        stories.forEach(story -> authorIds.add(story.getUser().getId()));

        Map<Long, Pet> petsByUser = new HashMap<>();
        storyRepository.findPetsByUserIds(authorIds).forEach(pet -> petsByUser.put(pet.getUser().getId(), pet));
        Map<Long, Long> likeCounts = toMap(storyLikeRepository.countByStories(storyIds));
        Map<Long, Long> commentCounts = toMap(storyCommentRepository.countByStories(storyIds));
        Set<Long> liked = new HashSet<>(storyLikeRepository.findLikedStoryIds(userId, storyIds));

        List<StoryListItemResponse> items = stories.stream().map(story -> {
            Pet pet = petsByUser.get(story.getUser().getId());
            return new StoryListItemResponse(
                    story.getId(),
                    pet == null ? null : pet.getId(),
                    pet == null ? null : pet.getName(),
                    pet == null || pet.getProfileImageKey() == null ? null
                            : storageService.presignGet(pet.getProfileImageKey()),
                    storageService.presignGet(story.getWebtoon().getImageUrl()),
                    story.getContent(),
                    likeCounts.getOrDefault(story.getId(), 0L).intValue(),
                    commentCounts.getOrDefault(story.getId(), 0L).intValue(),
                    liked.contains(story.getId()),
                    format(story.getCreatedAt()));
        }).toList();

        return new StoryListResponse(items, hasNext, hasNext ? stories.get(stories.size() - 1).getId() : null);
    }

    private static Map<Long, Long> toMap(List<StoryCount> counts) {
        Map<Long, Long> map = new HashMap<>();
        counts.forEach(count -> map.put(count.getStoryId(), count.getTotal()));
        return map;
    }

    private static String format(LocalDateTime time) {
        return time == null ? null : time.truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
}
