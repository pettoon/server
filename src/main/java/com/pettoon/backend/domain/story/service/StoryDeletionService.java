package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.global.storage.AfterCommitStorageCleaner;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 스토리 삭제 규칙. 스토리 관리의 삭제와 만화 삭제(D-4 교체, F-4)가 함께 쓴다.
 *
 * <p>한 트랜잭션에서 story_comment_likes → story_comments(답글 먼저) → story_likes → stories 순서로 지운다.
 * 개발 DB의 스토리 관련 외래키에는 ON DELETE 규칙이 없어서 이 순서를 코드가 지켜야 한다.
 */
@Service
@RequiredArgsConstructor
public class StoryDeletionService {

    private final EntityManager entityManager;
    private final AfterCommitStorageCleaner storageCleaner;

    /** 스토리와 딸린 댓글·좋아요를 지우고, 스토리의 원본 이미지 파일은 커밋 뒤에 지운다. 지운 스토리 수를 돌려준다. */
    @Transactional
    public int deleteStories(List<Story> stories) {
        if (stories.isEmpty()) {
            return 0;
        }
        Set<String> files = new LinkedHashSet<>();
        stories.forEach(story -> files.addAll(story.getSourceImageUrls()));

        deleteChain(stories.stream().map(Story::getId).toList());
        storageCleaner.deleteAfterCommit(files);
        return stories.size();
    }

    /** 파일 정리는 호출하는 쪽이 한다. (만화 삭제는 만화의 파일과 함께 한 번에 정리한다) */
    @Transactional
    public void deleteChain(Collection<Long> storyIds) {
        if (storyIds.isEmpty()) {
            return;
        }
        List<Long> commentIds = entityManager
                .createQuery("select c.id from StoryComment c where c.story.id in :storyIds", Long.class)
                .setParameter("storyIds", storyIds)
                .getResultList();
        if (!commentIds.isEmpty()) {
            execute("delete from StoryCommentLike l where l.comment.id in :ids", commentIds);
            execute("delete from StoryComment c where c.id in :ids and c.parentComment is not null", commentIds);
            execute("delete from StoryComment c where c.id in :ids", commentIds);
        }
        execute("delete from StoryLike l where l.story.id in :ids", storyIds);
        execute("delete from Story s where s.id in :ids", storyIds);
    }

    private void execute(String jpql, Collection<Long> ids) {
        entityManager.createQuery(jpql).setParameter("ids", ids).executeUpdate();
    }
}
