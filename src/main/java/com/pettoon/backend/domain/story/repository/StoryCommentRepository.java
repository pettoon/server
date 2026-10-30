
package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.StoryComment;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface StoryCommentRepository extends JpaRepository<StoryComment, Long> {

    // 1. 첫 페이지: 일반 댓글 오래된 순 조회
    @Query("""
            SELECT c
            FROM StoryComment c
            JOIN FETCH c.user
            WHERE c.story.id = :storyId
              AND c.parentComment IS NULL
            ORDER BY c.createdAt ASC, c.id ASC
            """)
    List<StoryComment> findRootCommentsFirst(
            @Param("storyId") Long storyId,
            Pageable pageable
    );

    // 2. 다음 페이지: 커서 이후 일반 댓글 조회
    @Query("""
            SELECT c
            FROM StoryComment c
            JOIN FETCH c.user
            WHERE c.story.id = :storyId
              AND c.parentComment IS NULL
              AND (
                  c.createdAt > :cursorCreatedAt
                  OR (
                      c.createdAt = :cursorCreatedAt
                      AND c.id > :cursorId
                  )
              )
            ORDER BY c.createdAt ASC, c.id ASC
            """)
    List<StoryComment> findRootCommentsNext(
            @Param("storyId") Long storyId,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );

    // 3. 조회한 일반 댓글들의 대댓글 일괄 조회
    @Query("""
            SELECT c
            FROM StoryComment c
            JOIN FETCH c.user
            WHERE c.parentComment.id IN :parentIds
            ORDER BY c.createdAt ASC, c.id ASC
            """)
    List<StoryComment> findRepliesByParentIds(
            @Param("parentIds") List<Long> parentIds
    );

    // 특정 스토리의 전체 댓글 수 조회 (일반 댓글 + 대댓글)
    long countByStory_Id(Long storyId);
}
