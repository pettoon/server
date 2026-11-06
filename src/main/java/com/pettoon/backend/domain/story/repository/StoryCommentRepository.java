
package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.StoryComment;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface StoryCommentRepository extends JpaRepository<StoryComment, Long> {

    // 첫 페이지: 차단 사용자 제외, 일반 댓글 오래된 순 조회
    @Query("""
        SELECT c
        FROM StoryComment c
        JOIN FETCH c.user
        WHERE c.story.id = :storyId
          AND c.parentComment IS NULL
          AND NOT EXISTS (
              SELECT ub.id
              FROM UserBlock ub
              WHERE (ub.blocker.id = :userId
                     AND ub.blocked.id = c.user.id)
                 OR (ub.blocker.id = c.user.id
                     AND ub.blocked.id = :userId)
          )
        ORDER BY c.createdAt ASC, c.id ASC
        """)
    List<StoryComment> findRootCommentsFirst(
            @Param("storyId") Long storyId,
            @Param("userId") Long userId,
            Pageable pageable
    );

    // 다음 페이지: 차단 사용자 제외, 커서 이후 일반 댓글 조회
    @Query("""
        SELECT c
        FROM StoryComment c
        JOIN FETCH c.user
        WHERE c.story.id = :storyId
          AND c.parentComment IS NULL
          AND NOT EXISTS (
              SELECT ub.id
              FROM UserBlock ub
              WHERE (ub.blocker.id = :userId
                     AND ub.blocked.id = c.user.id)
                 OR (ub.blocker.id = c.user.id
                     AND ub.blocked.id = :userId)
          )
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
            @Param("userId") Long userId,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );

    // 일반 댓글들의 대댓글 일괄 조회 - 차단 사용자 제외
    @Query("""
        SELECT c
        FROM StoryComment c
        JOIN FETCH c.user
        WHERE c.parentComment.id IN :parentIds
          AND NOT EXISTS (
              SELECT ub.id
              FROM UserBlock ub
              WHERE (ub.blocker.id = :userId
                     AND ub.blocked.id = c.user.id)
                 OR (ub.blocker.id = c.user.id
                     AND ub.blocked.id = :userId)
          )
        ORDER BY c.createdAt ASC, c.id ASC
        """)
    List<StoryComment> findRepliesByParentIds(
            @Param("parentIds") List<Long> parentIds,
            @Param("userId") Long userId
    );

    // 특정 스토리의 전체 댓글 수
    long countByStory_Id(Long storyId);

    // 회원탈퇴 시 삭제 대상 댓글 및 대댓글의 부모 관계 해제
    @Modifying
    @Query(value = """
            WITH RECURSIVE target_comments AS (
                SELECT c.id
                FROM story_comments c
                WHERE c.user_id = :userId
                   OR c.story_id IN (
                       SELECT s.id
                       FROM stories s
                       WHERE s.user_id = :userId
                   )

                UNION

                SELECT child.id
                FROM story_comments child
                JOIN target_comments parent
                  ON child.parent_comment_id = parent.id
            )
            UPDATE story_comments
            SET parent_comment_id = NULL
            WHERE parent_comment_id IN (
                SELECT id FROM target_comments
            )
            """, nativeQuery = true)
    int unlinkCommentsForWithdrawal(@Param("userId") Long userId);

    // 회원탈퇴 시 댓글 및 대댓글 삭제
    @Modifying
    @Query(value = """
            DELETE FROM story_comments
            WHERE user_id = :userId
               OR story_id IN (
                   SELECT s.id
                   FROM stories s
                   WHERE s.user_id = :userId
               )
            """, nativeQuery = true)
    int deleteCommentsForWithdrawal(@Param("userId") Long userId);

    // 미사용 테이블의 외래 키 데이터 정리
    // 댓글 좋아요 기능 구현과는 무관
    @Modifying
    @Query(value = """
            DELETE FROM story_comment_likes
            WHERE user_id = :userId
               OR comment_id IN (
                   SELECT c.id
                   FROM story_comments c
                   WHERE c.user_id = :userId
                      OR c.story_id IN (
                          SELECT s.id
                          FROM stories s
                          WHERE s.user_id = :userId
                      )
               )
            """, nativeQuery = true)
    int deleteCommentLikesForWithdrawal(@Param("userId") Long userId);
}
