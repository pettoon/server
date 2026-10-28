package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.story.entity.Story;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StoryRepository extends JpaRepository<Story, Long> {

    /** 내 스토리 첫 페이지. 최신(ID가 큰) 순. 만화 이미지를 함께 읽는다. */
    @EntityGraph(attributePaths = "webtoon")
    List<Story> findByUser_IdOrderByIdDesc(Long userId, Pageable pageable);

    /** 내 스토리 다음 페이지. cursor는 이전 페이지 마지막 스토리의 ID이다. */
    @EntityGraph(attributePaths = "webtoon")
    List<Story> findByUser_IdAndIdLessThanOrderByIdDesc(Long userId, Long cursor, Pageable pageable);

    long countByUser_Id(Long userId);

    /** 전체 공개(PUBLIC) 스토리 피드. 최신(ID가 큰) 순, cursor보다 ID가 작은 것만. 작성자와 만화를 함께 읽는다. */
    @EntityGraph(attributePaths = {"webtoon", "user"})
    @Query("select s from Story s where s.visibility = 'PUBLIC' and s.id < :cursor order by s.id desc")
    List<Story> findPublicFeed(@Param("cursor") Long cursor, Pageable pageable);

    /**
     * 친구 피드: 내가 팔로우하는 사용자의 스토리 중 전체 공개와 친구 공개. 내 스토리는 나오지 않는다.
     * 친구 공개는 작성자를 팔로우하는 사람이 볼 수 있다.
     */
    @EntityGraph(attributePaths = {"webtoon", "user"})
    @Query("select s from Story s where s.id < :cursor "
            + "and s.user.id in (select f.following.id from Follow f where f.follower.id = :userId) "
            + "order by s.id desc")
    List<Story> findFriendFeed(@Param("userId") Long userId, @Param("cursor") Long cursor, Pageable pageable);

    /** 작성자들의 반려동물 (피드의 반려동물 이름·프로필 사진용). 사용자당 1마리다. */
    @Query("select p from Pet p where p.user.id in :userIds")
    List<Pet> findPetsByUserIds(@Param("userIds") Collection<Long> userIds);

    @EntityGraph(attributePaths = "webtoon")
    Optional<Story> findByIdAndUser_Id(Long id, Long userId);

    List<Story> findByIdInAndUser_Id(Collection<Long> ids, Long userId);
}
