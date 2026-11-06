package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryVisibility;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface StoryRepository extends JpaRepository<Story, Long> {

    // 최신순 - 첫 페이지
    @Query("""
            SELECT s
            FROM Story s
            WHERE s.user.id = :userId
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Story> findMyStoriesLatestFirst(
            @Param("userId") Long userId,
            Pageable pageable
    );

    // 최신순 - 다음 페이지
    @Query("""
            SELECT s
            FROM Story s
            WHERE s.user.id = :userId
              AND (
                  s.createdAt < :cursorCreatedAt
                  OR (s.createdAt = :cursorCreatedAt AND s.id < :cursorId)
              )
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Story> findMyStoriesLatest(
            @Param("userId") Long userId,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );

    // 오래된순 - 첫 페이지
    @Query("""
            SELECT s
            FROM Story s
            WHERE s.user.id = :userId
            ORDER BY s.createdAt ASC, s.id ASC
            """)
    List<Story> findMyStoriesOldestFirst(
            @Param("userId") Long userId,
            Pageable pageable
    );

    // 오래된순 - 다음 페이지
    @Query("""
            SELECT s
            FROM Story s
            WHERE s.user.id = :userId
              AND (
                  s.createdAt > :cursorCreatedAt
                  OR (s.createdAt = :cursorCreatedAt AND s.id > :cursorId)
              )
            ORDER BY s.createdAt ASC, s.id ASC
            """)
    List<Story> findMyStoriesOldest(
            @Param("userId") Long userId,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );

    // 전체 공개 스토리 - 첫 페이지
    @Query("""
    SELECT s
    FROM Story s
    JOIN FETCH s.webtoon w
    JOIN FETCH w.generation g
    JOIN FETCH g.pet
    WHERE s.visibility = :visibility
      AND NOT EXISTS (
          SELECT ub.id
          FROM UserBlock ub
          WHERE (ub.blocker.id = :userId
                 AND ub.blocked.id = s.user.id)
             OR (ub.blocker.id = s.user.id
                 AND ub.blocked.id = :userId)
      )
    ORDER BY s.createdAt DESC, s.id DESC
    """)
    List<Story> findPublicStoriesFirst(
            @Param("userId") Long userId,
            @Param("visibility") StoryVisibility visibility,
            Pageable pageable
    );

    // 전체 공개 스토리 - 다음 페이지
    @Query("""
    SELECT s
    FROM Story s
    JOIN FETCH s.webtoon w
    JOIN FETCH w.generation g
    JOIN FETCH g.pet
    WHERE s.visibility = :visibility
      AND NOT EXISTS (
          SELECT ub.id
          FROM UserBlock ub
          WHERE (ub.blocker.id = :userId
                 AND ub.blocked.id = s.user.id)
             OR (ub.blocker.id = s.user.id
                 AND ub.blocked.id = :userId)
      )
      AND (
          s.createdAt < :cursorCreatedAt
          OR (s.createdAt = :cursorCreatedAt AND s.id < :cursorId)
      )
    ORDER BY s.createdAt DESC, s.id DESC
    """)
    List<Story> findPublicStoriesNext(
            @Param("userId") Long userId,
            @Param("visibility") StoryVisibility visibility,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );

    // 친구 공개 스토리 - 첫 페이지
    @Query("""
    SELECT s
    FROM Story s
    JOIN FETCH s.webtoon w
    JOIN FETCH w.generation g
    JOIN FETCH g.pet
    WHERE s.visibility = :visibility
      AND s.user.id <> :userId
      AND EXISTS (
          SELECT f.id
          FROM Follow f
          WHERE f.follower.id = :userId
            AND f.following.id = s.user.id
      )
      AND EXISTS (
          SELECT f.id
          FROM Follow f
          WHERE f.follower.id = s.user.id
            AND f.following.id = :userId
      )
      AND NOT EXISTS (
          SELECT ub.id
          FROM UserBlock ub
          WHERE (ub.blocker.id = :userId
                 AND ub.blocked.id = s.user.id)
             OR (ub.blocker.id = s.user.id
                 AND ub.blocked.id = :userId)
      )
    ORDER BY s.createdAt DESC, s.id DESC
    """)
    List<Story> findFriendStoriesFirst(
            @Param("userId") Long userId,
            @Param("visibility") StoryVisibility visibility,
            Pageable pageable
    );

    // 친구 공개 스토리 - 다음 페이지
    @Query("""
    SELECT s
    FROM Story s
    JOIN FETCH s.webtoon w
    JOIN FETCH w.generation g
    JOIN FETCH g.pet
    WHERE s.visibility = :visibility
      AND s.user.id <> :userId
      AND EXISTS (
          SELECT f.id
          FROM Follow f
          WHERE f.follower.id = :userId
            AND f.following.id = s.user.id
      )
      AND EXISTS (
          SELECT f.id
          FROM Follow f
          WHERE f.follower.id = s.user.id
            AND f.following.id = :userId
      )
      AND NOT EXISTS (
          SELECT ub.id
          FROM UserBlock ub
          WHERE (ub.blocker.id = :userId
                 AND ub.blocked.id = s.user.id)
             OR (ub.blocker.id = s.user.id
                 AND ub.blocked.id = :userId)
      )
      AND (
          s.createdAt < :cursorCreatedAt
          OR (s.createdAt = :cursorCreatedAt AND s.id < :cursorId)
      )
    ORDER BY s.createdAt DESC, s.id DESC
    """)
    List<Story> findFriendStoriesNext(
            @Param("userId") Long userId,
            @Param("visibility") StoryVisibility visibility,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );

    // 친구 스토리 커서 접근 권한 확인
    @Query("""
    SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END
    FROM Story s
    WHERE s.id = :storyId
      AND s.visibility = :visibility
      AND s.user.id <> :userId
      AND EXISTS (
          SELECT f.id
          FROM Follow f
          WHERE f.follower.id = :userId
            AND f.following.id = s.user.id
      )
      AND EXISTS (
          SELECT f.id
          FROM Follow f
          WHERE f.follower.id = s.user.id
            AND f.following.id = :userId
      )
      AND NOT EXISTS (
          SELECT ub.id
          FROM UserBlock ub
          WHERE (ub.blocker.id = :userId
                 AND ub.blocked.id = s.user.id)
             OR (ub.blocker.id = s.user.id
                 AND ub.blocked.id = :userId)
      )
    """)
    boolean existsAccessibleFriendStory(
            @Param("userId") Long userId,
            @Param("storyId") Long storyId,
            @Param("visibility") StoryVisibility visibility
    );

    // 프로필 스토리 - 첫 페이지
    @Query("""
    SELECT s
    FROM Story s
    JOIN FETCH s.webtoon w
    WHERE s.user.id = :targetUserId
      AND (:canViewFriends = true OR s.visibility = :publicVisibility)
    ORDER BY s.createdAt DESC, s.id DESC
    """)
    List<Story> findProfileStoriesFirst(
            @Param("targetUserId") Long targetUserId,
            @Param("canViewFriends") boolean canViewFriends,
            @Param("publicVisibility") StoryVisibility publicVisibility,
            Pageable pageable
    );

    // 프로필 스토리 - 다음 페이지
    @Query("""
    SELECT s
    FROM Story s
    JOIN FETCH s.webtoon w
    WHERE s.user.id = :targetUserId
      AND (:canViewFriends = true OR s.visibility = :publicVisibility)
      AND (
          s.createdAt < :cursorCreatedAt
          OR (s.createdAt = :cursorCreatedAt AND s.id < :cursorId)
      )
    ORDER BY s.createdAt DESC, s.id DESC
    """)
    List<Story> findProfileStoriesNext(
            @Param("targetUserId") Long targetUserId,
            @Param("canViewFriends") boolean canViewFriends,
            @Param("publicVisibility") StoryVisibility publicVisibility,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );

    // 프로필에서 조회 가능한 스토리 수
    @Query("""
    SELECT COUNT(s)
    FROM Story s
    WHERE s.user.id = :targetUserId
      AND (:canViewFriends = true OR s.visibility = :publicVisibility)
    """)
    long countVisibleProfileStories(
            @Param("targetUserId") Long targetUserId,
            @Param("canViewFriends") boolean canViewFriends,
            @Param("publicVisibility") StoryVisibility publicVisibility
    );

    // 회원탈퇴 시 사용자가 작성한 모든 스토리 조회
    List<Story> findByUser_Id(Long userId);

    @Modifying
    @Query("""
    DELETE FROM Story s
    WHERE s.user.id = :userId
    """)
    int deleteForWithdrawal(@Param("userId") Long userId);

    // 탈퇴자의 웹툰을 참조하는 스토리가 존재하는지 확인
    @Query("""
    SELECT COUNT(s)
    FROM Story s
    WHERE s.webtoon.user.id = :userId
      AND s.user.id <> :userId
    """)
    long countOtherUsersStoriesOnMyWebtoons(
            @Param("userId") Long userId
    );
}