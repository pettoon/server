package com.pettoon.backend.domain.webtoon.repository;

import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WebtoonRepository extends JpaRepository<Webtoon, Long> {

    Optional<Webtoon> findByIdAndUser_Id(Long id, Long userId);

    Optional<Webtoon> findByUser_IdAndRecordDate(Long userId, LocalDate recordDate);

    List<Webtoon> findByUser_IdAndRecordDateBetweenOrderByRecordDateAsc(
            Long userId, LocalDate from, LocalDate to
    );

    long countByUser_Id(Long userId);

    long countByUser_IdAndRecordDateBetween(Long userId, LocalDate from, LocalDate to);

    /** 이 만화를 담고 있는 앨범 ID 목록 */
    @Query("select aw.album.id from AlbumWebtoon aw where aw.webtoon.id = :webtoonId order by aw.album.id")
    List<Long> findAlbumIdsByWebtoonId(@Param("webtoonId") Long webtoonId);

    /** 이 만화로 올린 스토리 수 (만화를 지울 때 함께 지워지는 스토리를 알리는 데 쓴다) */
    @Query("select count(s) from Story s where s.webtoon.id = :webtoonId")
    long countStoriesByWebtoonId(@Param("webtoonId") Long webtoonId);

}
