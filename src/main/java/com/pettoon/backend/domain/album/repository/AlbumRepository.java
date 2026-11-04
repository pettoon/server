package com.pettoon.backend.domain.album.repository;

import com.pettoon.backend.domain.album.entity.Album;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AlbumRepository extends JpaRepository<Album, Long> {

    Optional<Album> findByIdAndUser_Id(Long id, Long userId);

    boolean existsByIdAndUser_Id(Long id, Long userId);

    /** 최근에 만든 앨범부터 */
    List<Album> findByUser_IdOrderByIdDesc(Long userId);

    /** 회원탈퇴 시 사용자의 앨범 삭제 */
    @Modifying
    @Query("""
    DELETE FROM Album a
    WHERE a.user.id = :userId
    """)
    int deleteForWithdrawal(@Param("userId") Long userId);

    // 탈퇴자의 웹툰을 표지로 사용하는 앨범의 표지 참조 해제
    @Modifying
    @Query("""
    UPDATE Album a
    SET a.coverWebtoonId = null
    WHERE a.coverWebtoonId IN (
        SELECT w.id
        FROM Webtoon w
        WHERE w.user.id = :userId
    )
    """)
    int clearCoverForWithdrawal(@Param("userId") Long userId);
}
