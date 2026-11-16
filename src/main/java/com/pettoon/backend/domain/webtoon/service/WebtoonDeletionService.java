package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.global.storage.AfterCommitStorageCleaner;
import com.pettoon.backend.global.storage.ThumbnailKeys;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 만화 삭제 규칙(D-4 교체, F-4 삭제 공통, 2026-10-27 결정).
 *
 * <p>한 트랜잭션에서 story_comment_likes → story_comments(답글 먼저) → story_likes → stories → album_webtoons →
 * webtoons 순서로 지운다. 개발 DB의 스토리 외래키에는 ON DELETE 규칙이 없어서 이 순서를 코드가 지켜야 한다.
 * 파일(합성 이미지와 그 축소본, 컷, 원본 사진, 지워진 스토리의 원본 사진)은 커밋 뒤에 지운다.
 * 생성 건(webtoon_generations) 행은 한도 집계에 쓰이므로 남기고, 파일 참조만 비운다.
 */
@Service
@RequiredArgsConstructor
public class WebtoonDeletionService {

    private final EntityManager entityManager;
    private final AfterCommitStorageCleaner storageCleaner;

    /** 만화와 연결된 스토리(좋아요·댓글 포함)를 지우고, 함께 지워진 스토리 수를 돌려준다. */
    @Transactional
    public int deleteWithStories(Webtoon webtoon) {
        Long webtoonId = webtoon.getId();
        Set<String> files = new LinkedHashSet<>();
        files.add(webtoon.getImageUrl());
        // 목록용 축소본도 함께 지운다. DB에 저장한 키와 규칙으로 만든 키가 같으면 한 번만 지우고,
        // 키를 저장하지 못했지만 파일은 남은 경우도 규칙으로 찾아 지운다.
        files.add(webtoon.getThumbnailKey());
        files.add(ThumbnailKeys.of(webtoon.getImageUrl()));

        WebtoonGeneration generation = webtoon.getGeneration();
        if (generation != null) {
            files.add(generation.getResultImageUrl());
            addAll(files, generation.getResultCutImageUrls());
            addAll(files, generation.getSourceImageUrls());
            generation.clearFiles();

            // 컷 수정(E-1)으로 만든 수정본 파일도 함께 정리한다.
            List<WebtoonGeneration> revisions = entityManager
                    .createQuery("select g from WebtoonGeneration g where g.parent.id = :parentId",
                            WebtoonGeneration.class)
                    .setParameter("parentId", generation.getId())
                    .getResultList();
            for (WebtoonGeneration revision : revisions) {
                files.add(revision.getResultImageUrl());
                addAll(files, revision.getResultCutImageUrls());
                // 선택하지 않고 남은 새 사진(원본 이미지 변경 수정에서 올린 사진)도 정리한다.
                addAll(files, revision.getSourceImageUrls());
                revision.clearFiles();
            }
        }

        List<Story> stories = entityManager
                .createQuery("select s from Story s where s.webtoon.id = :webtoonId", Story.class)
                .setParameter("webtoonId", webtoonId)
                .getResultList();

        if (!stories.isEmpty()) {
            for (Story story : stories) {
                addAll(files, story.getSourceImageUrls());
            }
            List<Long> storyIds = stories.stream().map(Story::getId).toList();
            List<Long> commentIds = entityManager
                    .createQuery("select c.id from StoryComment c where c.story.id in :storyIds", Long.class)
                    .setParameter("storyIds", storyIds)
                    .getResultList();
            if (!commentIds.isEmpty()) {
                execute("delete from StoryCommentLike l where l.comment.id in :ids", "ids", commentIds);
                execute("delete from StoryComment c where c.id in :ids and c.parentComment is not null",
                        "ids", commentIds);
                execute("delete from StoryComment c where c.id in :ids", "ids", commentIds);
            }
            execute("delete from StoryLike l where l.story.id in :ids", "ids", storyIds);
            execute("delete from Story s where s.id in :ids", "ids", storyIds);
        }

        // 실제 DB에는 ON DELETE CASCADE가 있지만, DB 설정과 상관없이 같은 결과가 되도록 직접 지운다.
        execute("delete from AlbumWebtoon aw where aw.webtoon.id in :ids", "ids", List.of(webtoonId));
        execute("delete from Webtoon w where w.id in :ids", "ids", List.of(webtoonId));

        storageCleaner.deleteAfterCommit(files);
        return stories.size();
    }

    private void execute(String jpql, String parameter, Collection<Long> ids) {
        entityManager.createQuery(jpql).setParameter(parameter, ids).executeUpdate();
    }

    private static void addAll(Set<String> files, Collection<String> keys) {
        if (keys != null) {
            files.addAll(keys);
        }
    }
}
