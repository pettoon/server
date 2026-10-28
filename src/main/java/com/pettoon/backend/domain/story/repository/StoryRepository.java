package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.Story;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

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

    @EntityGraph(attributePaths = "webtoon")
    Optional<Story> findByIdAndUser_Id(Long id, Long userId);

    List<Story> findByIdInAndUser_Id(Collection<Long> ids, Long userId);
}
