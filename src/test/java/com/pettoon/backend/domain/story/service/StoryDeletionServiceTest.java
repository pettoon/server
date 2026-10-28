package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.global.storage.AfterCommitStorageCleaner;
import com.pettoon.backend.support.JdbcTestData;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

// local 프로파일(application-local.yaml)은 ddl-auto가 none이라, 인메모리 H2에 테이블이 생기도록 지정한다.
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class StoryDeletionServiceTest {

    @Autowired private StoryRepository storyRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbcTemplate;

    private JdbcTestData data;
    private AfterCommitStorageCleaner cleaner;
    private StoryDeletionService service;

    private long ownerId;
    private long commenterId;
    private long storyA;
    private long storyB;
    private long storyKeep;

    @BeforeEach
    void setUp() {
        data = new JdbcTestData(jdbcTemplate);
        data.ensureGenerationTable();
        cleaner = mock(AfterCommitStorageCleaner.class);
        service = new StoryDeletionService(entityManager, cleaner);

        ownerId = data.insertUser(900000001L);
        commenterId = data.insertUser(900000002L);
        long petId = data.insertPet(ownerId);
        long webtoon = data.insertWebtoon(ownerId, petId, LocalDate.of(2026, 10, 28), "dev/w/m.png", false);

        storyA = data.insertStory(ownerId, webtoon);
        storyB = data.insertStory(ownerId, webtoon);
        storyKeep = data.insertStory(ownerId, webtoon);
        jdbcTemplate.update("UPDATE stories SET source_image_urls = '[\"dev/s/a1.jpg\",\"dev/s/a2.jpg\"]' FORMAT JSON WHERE id = ?", storyA);
        jdbcTemplate.update("UPDATE stories SET source_image_urls = '[\"dev/s/b1.jpg\"]' FORMAT JSON WHERE id = ?", storyB);
        jdbcTemplate.update("UPDATE stories SET source_image_urls = '[\"dev/s/keep.jpg\"]' FORMAT JSON WHERE id = ?", storyKeep);

        // 지울 스토리 A: 댓글, 그 답글, 스토리 좋아요, 댓글 좋아요
        long comment = data.insertComment(storyA, commenterId, null);
        long reply = data.insertComment(storyA, ownerId, comment);
        data.insertStoryLike(storyA, commenterId);
        data.insertCommentLike(comment, ownerId);
        data.insertCommentLike(reply, commenterId);
        // 지울 스토리 B: 좋아요만
        data.insertStoryLike(storyB, commenterId);
        // 남길 스토리: 댓글과 좋아요
        long keepComment = data.insertComment(storyKeep, commenterId, null);
        data.insertStoryLike(storyKeep, commenterId);
        data.insertCommentLike(keepComment, ownerId);
    }

    @Test
    void 선택한_스토리와_딸린_댓글_답글_좋아요를_모두_지운다() {
        List<Story> stories = storyRepository.findByIdInAndUser_Id(List.of(storyA, storyB), ownerId);

        int deleted = service.deleteStories(stories);
        entityManager.flush();

        assertThat(deleted).isEqualTo(2);
        assertThat(data.count("stories", "id IN (?, ?)", storyA, storyB)).isZero();
        assertThat(data.count("story_comments", "story_id IN (?, ?)", storyA, storyB)).isZero();
        assertThat(data.count("story_likes", "story_id IN (?, ?)", storyA, storyB)).isZero();
        assertThat(data.count("story_comment_likes", "comment_id NOT IN (SELECT id FROM story_comments)")).isZero();
    }

    @Test
    void 남길_스토리의_댓글과_좋아요는_그대로_둔다() {
        service.deleteStories(storyRepository.findByIdInAndUser_Id(List.of(storyA, storyB), ownerId));
        entityManager.flush();

        assertThat(data.count("stories", "id = ?", storyKeep)).isEqualTo(1);
        assertThat(data.count("story_comments", "story_id = ?", storyKeep)).isEqualTo(1);
        assertThat(data.count("story_likes", "story_id = ?", storyKeep)).isEqualTo(1);
        assertThat(data.count("story_comment_likes", "1 = 1")).isEqualTo(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 지운_스토리의_원본_사진만_커밋_뒤_정리_대상이_된다() {
        service.deleteStories(storyRepository.findByIdInAndUser_Id(List.of(storyA, storyB), ownerId));

        ArgumentCaptor<Collection<String>> keys = ArgumentCaptor.forClass(Collection.class);
        verify(cleaner).deleteAfterCommit(keys.capture());
        assertThat(keys.getValue()).containsExactlyInAnyOrder("dev/s/a1.jpg", "dev/s/a2.jpg", "dev/s/b1.jpg");
    }

    @Test
    void 빈_목록이면_아무것도_하지_않는다() {
        assertThat(service.deleteStories(List.of())).isZero();

        verifyNoInteractions(cleaner);
        assertThat(data.count("stories", "1 = 1")).isEqualTo(3);
    }
}
