package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

// 실제 DB에 가깝게 H2에서 삭제 순서와 범위를 확인한다. (local 프로파일은 ddl-auto가 none이라 create-drop 지정)
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class WebtoonDeletionServiceTest {

    @Autowired private WebtoonRepository webtoonRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbcTemplate;

    private JdbcTestData data;
    private AfterCommitStorageCleaner cleaner;
    private WebtoonDeletionService service;

    private long ownerId;
    private long commenterId;
    private long targetWebtoonId;
    private long targetGenerationId;
    private long revisionId;
    private long otherWebtoonId;
    private long targetStoryId;
    private long otherStoryId;

    @BeforeEach
    void setUp() {
        data = new JdbcTestData(jdbcTemplate);
        data.ensureGenerationTable();
        cleaner = mock(AfterCommitStorageCleaner.class);
        service = new WebtoonDeletionService(entityManager, cleaner);

        ownerId = data.insertUser(900000001L);
        commenterId = data.insertUser(900000002L);
        long petId = data.insertPet(ownerId);

        // 지울 만화: 앨범에 담겨 있고, 스토리 1개(원본 사진 1장), 댓글 1개와 그 답글 1개, 좋아요들
        targetWebtoonId = data.insertWebtoon(ownerId, petId, LocalDate.of(2026, 10, 28), "dev/w/target-merged.png", false);
        targetGenerationId = jdbcTemplate.queryForObject(
                "SELECT generation_id FROM webtoons WHERE id = ?", Long.class, targetWebtoonId);
        jdbcTemplate.update("UPDATE webtoon_generations SET result_image_url = ?, "
                        + "result_cut_image_urls = '[\"dev/w/c1.png\",\"dev/w/c2.png\",\"dev/w/c3.png\"]' FORMAT JSON, "
                        + "source_image_urls = '[\"dev/w/s1.jpg\",\"dev/w/s2.jpg\",\"dev/w/s3.jpg\"]' FORMAT JSON "
                        + "WHERE id = ?", "dev/w/target-merged.png", targetGenerationId);
        data.insertAlbumWebtoon(data.insertAlbum(ownerId, "앨범"), targetWebtoonId);
        // 컷 수정(E-1)으로 만든 수정본: 부모 생성 건에 딸려 있고 파일이 있다
        revisionId = data.insertRevision(ownerId, petId, targetGenerationId, "dev/w/rev-merged.png",
                "dev/w/rev-c1.png", "dev/w/rev-c2.png", "dev/w/rev-c3.png");

        targetStoryId = data.insertStory(ownerId, targetWebtoonId);
        jdbcTemplate.update("UPDATE stories SET source_image_urls = '[\"dev/story/o1.jpg\"]' FORMAT JSON WHERE id = ?",
                targetStoryId);
        long comment = data.insertComment(targetStoryId, commenterId, null);
        long reply = data.insertComment(targetStoryId, ownerId, comment);
        data.insertStoryLike(targetStoryId, commenterId);
        data.insertCommentLike(comment, ownerId);
        data.insertCommentLike(reply, commenterId);

        // 지우지 않을 다른 날의 만화와 스토리
        otherWebtoonId = data.insertWebtoon(ownerId, petId, LocalDate.of(2026, 10, 27), "dev/w/other-merged.png", false);
        otherStoryId = data.insertStory(ownerId, otherWebtoonId);
        long otherComment = data.insertComment(otherStoryId, commenterId, null);
        data.insertStoryLike(otherStoryId, commenterId);
        data.insertCommentLike(otherComment, ownerId);
    }

    @Test
    void 만화와_연결된_스토리_댓글_답글_좋아요_앨범_연결을_모두_지운다() {
        Webtoon webtoon = webtoonRepository.findById(targetWebtoonId).orElseThrow();

        int deletedStories = service.deleteWithStories(webtoon);
        entityManager.flush();

        assertThat(deletedStories).isEqualTo(1);
        assertThat(data.count("webtoons", "id = ?", targetWebtoonId)).isZero();
        assertThat(data.count("stories", "webtoon_id = ?", targetWebtoonId)).isZero();
        assertThat(data.count("story_comments", "story_id = ?", targetStoryId)).isZero();
        assertThat(data.count("story_likes", "story_id = ?", targetStoryId)).isZero();
        assertThat(data.count("story_comment_likes", "comment_id IN (SELECT id FROM story_comments)")).isEqualTo(1);
        assertThat(data.count("album_webtoons", "webtoon_id = ?", targetWebtoonId)).isZero();
    }

    @Test
    void 다른_만화의_스토리와_댓글과_좋아요는_그대로_둔다() {
        service.deleteWithStories(webtoonRepository.findById(targetWebtoonId).orElseThrow());
        entityManager.flush();

        assertThat(data.count("webtoons", "id = ?", otherWebtoonId)).isEqualTo(1);
        assertThat(data.count("stories", "id = ?", otherStoryId)).isEqualTo(1);
        assertThat(data.count("story_comments", "story_id = ?", otherStoryId)).isEqualTo(1);
        assertThat(data.count("story_likes", "story_id = ?", otherStoryId)).isEqualTo(1);
        assertThat(data.count("story_comment_likes", "1 = 1")).isEqualTo(1);
    }

    @Test
    void 생성_건_행은_남기고_파일_참조만_비운다() {
        service.deleteWithStories(webtoonRepository.findById(targetWebtoonId).orElseThrow());
        entityManager.flush();

        assertThat(data.count("webtoon_generations", "id = ?", targetGenerationId)).isEqualTo(1);
        assertThat(data.count("webtoon_generations", "id = ? AND result_image_url IS NULL "
                + "AND result_cut_image_urls IS NULL", targetGenerationId)).isEqualTo(1);
        String sources = jdbcTemplate.queryForObject(
                "SELECT CAST(source_image_urls AS VARCHAR) FROM webtoon_generations WHERE id = ?",
                String.class, targetGenerationId);
        assertThat(sources).isEqualTo("[]");
    }

    @Test
    @SuppressWarnings("unchecked")
    void 지울_파일은_합성_이미지_컷_원본_사진_스토리_원본이고_다른_만화의_파일은_빠진다() {
        service.deleteWithStories(webtoonRepository.findById(targetWebtoonId).orElseThrow());

        ArgumentCaptor<Collection<String>> keys = ArgumentCaptor.forClass(Collection.class);
        verify(cleaner).deleteAfterCommit(keys.capture());
        // 저장하지 않은 키(null)는 지우기 쪽에서 걸러지므로 비교에서 뺀다
        assertThat(keys.getValue().stream().filter(java.util.Objects::nonNull).toList()).containsExactlyInAnyOrder(
                "dev/w/target-merged.png", "dev/w/target-merged-thumb.jpg",
                "dev/w/c1.png", "dev/w/c2.png", "dev/w/c3.png",
                "dev/w/s1.jpg", "dev/w/s2.jpg", "dev/w/s3.jpg",
                "dev/story/o1.jpg",
                "dev/w/rev-merged.png", "dev/w/rev-c1.png", "dev/w/rev-c2.png", "dev/w/rev-c3.png");
    }

    @Test
    void 컷_수정본_행은_남기고_파일_참조만_비운다() {
        service.deleteWithStories(webtoonRepository.findById(targetWebtoonId).orElseThrow());
        entityManager.flush();

        assertThat(data.count("webtoon_generations", "id = ?", revisionId)).isEqualTo(1);
        assertThat(data.count("webtoon_generations", "id = ? AND result_image_url IS NULL "
                + "AND result_cut_image_urls IS NULL", revisionId)).isEqualTo(1);
    }

    @Test
    void 스토리가_없는_만화도_지운다() {
        // 다른 날의 만화에서 스토리를 먼저 지워 둔다
        jdbcTemplate.update("DELETE FROM story_comment_likes");
        jdbcTemplate.update("DELETE FROM story_comments");
        jdbcTemplate.update("DELETE FROM story_likes");
        jdbcTemplate.update("DELETE FROM stories WHERE webtoon_id = ?", otherWebtoonId);

        int deletedStories = service.deleteWithStories(webtoonRepository.findById(otherWebtoonId).orElseThrow());
        entityManager.flush();

        assertThat(deletedStories).isZero();
        assertThat(data.count("webtoons", "id = ?", otherWebtoonId)).isZero();
        verify(cleaner).deleteAfterCommit(anyCollection());
    }
}
