package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.support.JdbcTestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// local 프로파일(application-local.yaml)은 ddl-auto가 none이라, 인메모리 H2에 테이블이 생기도록 지정한다.
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class StoryLikeRepositoryTest {

    @Autowired private StoryLikeRepository storyLikeRepository;
    @Autowired private StoryCommentRepository storyCommentRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private JdbcTestData data;
    private long userId;
    private long otherUserId;
    private long story1;
    private long story2;
    private long story3;

    @BeforeEach
    void setUp() {
        data = new JdbcTestData(jdbcTemplate);
        data.ensureGenerationTable();
        userId = data.insertUser(900000011L);
        otherUserId = data.insertUser(900000012L);
        long petId = data.insertPet(userId);
        long webtoonId = data.insertWebtoon(userId, petId, LocalDate.of(2026, 10, 28), "dev/w/m.png", false);
        story1 = data.insertStory(userId, webtoonId);
        story2 = data.insertStory(userId, webtoonId);
        story3 = data.insertStory(userId, webtoonId); // 좋아요·댓글 없음
    }

    private static Map<Long, Long> asMap(List<StoryCount> counts) {
        return counts.stream().collect(Collectors.toMap(StoryCount::getStoryId, StoryCount::getTotal));
    }

    @Test
    void 좋아요_여부와_수를_센다() {
        data.insertStoryLike(story1, userId);
        data.insertStoryLike(story1, otherUserId);

        assertThat(storyLikeRepository.existsByStory_IdAndUser_Id(story1, userId)).isTrue();
        assertThat(storyLikeRepository.existsByStory_IdAndUser_Id(story2, userId)).isFalse();
        assertThat(storyLikeRepository.countByStory_Id(story1)).isEqualTo(2);
        assertThat(storyLikeRepository.countByStory_Id(story2)).isZero();
    }

    @Test
    void 좋아요를_취소하면_내_것만_지우고_지운_행_수를_돌려준다() {
        data.insertStoryLike(story1, userId);
        data.insertStoryLike(story1, otherUserId);

        assertThat(storyLikeRepository.deleteByStoryAndUser(story1, userId)).isEqualTo(1);
        assertThat(storyLikeRepository.deleteByStoryAndUser(story1, userId)).isZero();

        assertThat(data.count("story_likes", "story_id = ?", story1)).isEqualTo(1);
        assertThat(storyLikeRepository.existsByStory_IdAndUser_Id(story1, otherUserId)).isTrue();
    }

    @Test
    void 스토리별_좋아요_수는_없는_스토리를_결과에서_뺀다() {
        data.insertStoryLike(story1, userId);
        data.insertStoryLike(story1, otherUserId);
        data.insertStoryLike(story2, userId);

        Map<Long, Long> counts = asMap(storyLikeRepository.countByStories(List.of(story1, story2, story3)));

        assertThat(counts).containsOnly(Map.entry(story1, 2L), Map.entry(story2, 1L));
    }

    @Test
    void 내가_좋아요한_스토리만_골라낸다() {
        data.insertStoryLike(story1, userId);
        data.insertStoryLike(story2, otherUserId);

        assertThat(storyLikeRepository.findLikedStoryIds(userId, List.of(story1, story2, story3)))
                .containsExactly(story1);
    }

    @Test
    void 스토리별_댓글_수는_답글을_포함한다() {
        long comment = data.insertComment(story1, userId, null);
        data.insertComment(story1, otherUserId, comment); // 답글
        data.insertComment(story2, userId, null);

        Map<Long, Long> counts = asMap(storyCommentRepository.countByStories(List.of(story1, story2, story3)));

        assertThat(counts).containsOnly(Map.entry(story1, 2L), Map.entry(story2, 1L));
    }
}
