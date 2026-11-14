package com.pettoon.backend.domain.webtoon.repository;

import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WebtoonRepository extends JpaRepository<Webtoon, Long> {

    Optional<Webtoon> findByIdAndUser_Id(Long id, Long userId);

    /** 컷 이미지(홈·캘린더)를 쓰므로 생성 건을 함께 읽는다. */
    @EntityGraph(attributePaths = "generation")
    Optional<Webtoon> findByUser_IdAndRecordDate(Long userId, LocalDate recordDate);

    /** 이 생성 건으로 이미 일기를 저장했는지 */
    boolean existsByGeneration_Id(Long generationId);

    /** 이 생성 건으로 저장한 만화. 아직 저장 전이면 비어 있다. */
    Optional<Webtoon> findByGeneration_Id(Long generationId);

    /** 날짜마다 썸네일(첫 컷)을 위해 생성 건이 필요하므로 함께 읽는다. */
    @EntityGraph(attributePaths = "generation")
    List<Webtoon> findByUser_IdAndRecordDateBetweenOrderByRecordDateAsc(
            Long userId, LocalDate from, LocalDate to
    );

    long countByUser_Id(Long userId);

    /** 목록용 축소본이 아직 없는 만화를 id 순서로 조회한다. 기존 데이터에 축소본을 채울 때 lastId 이후부터 이어서 읽는다. */
    @Query("select w from Webtoon w where w.thumbnailKey is null and w.id > :lastId order by w.id asc")
    List<Webtoon> findWithoutThumbnail(@Param("lastId") long lastId, Pageable pageable);

    /**
     * 축소본 키를 저장한다. 그 사이 이미지가 바뀌었거나(imageUrl이 다름) 이미 축소본이 있으면 바꾸지 않고 0을 돌려준다.
     * 수정 시각은 바꾸지 않는다.
     */
    @Modifying
    @Query("update Webtoon w set w.thumbnailKey = :thumbnailKey "
            + "where w.id = :id and w.imageUrl = :imageUrl and w.thumbnailKey is null")
    int setThumbnailKey(@Param("id") Long id, @Param("imageUrl") String imageUrl,
                        @Param("thumbnailKey") String thumbnailKey);

    long countByUser_IdAndRecordDateBetween(Long userId, LocalDate from, LocalDate to);

    /** 주어진 ID 중 내 만화만 돌려준다 */
    List<Webtoon> findByIdInAndUser_Id(Collection<Long> ids, Long userId);

    @Query("select count(w) from Webtoon w where w.user.id = :userId and w.isFavorite = true")
    long countFavorites(@Param("userId") Long userId);

    /** 갤러리 목록. before보다 이전 날짜만, 최신 날짜 순. 날짜는 사용자당 유니크라 커서로 쓸 수 있다. */
    @Query("select w from Webtoon w where w.user.id = :userId and w.recordDate < :before "
            + "and (:favoriteOnly = false or w.isFavorite = true) order by w.recordDate desc")
    List<Webtoon> findGallery(
            @Param("userId") Long userId,
            @Param("before") LocalDate before,
            @Param("favoriteOnly") boolean favoriteOnly,
            Pageable pageable
    );

    /** 갤러리 목록 중 앨범에 담긴 만화만 */
    @Query("select w from Webtoon w join AlbumWebtoon aw on aw.webtoon = w "
            + "where w.user.id = :userId and aw.album.id = :albumId and w.recordDate < :before "
            + "and (:favoriteOnly = false or w.isFavorite = true) order by w.recordDate desc")
    List<Webtoon> findGalleryByAlbum(
            @Param("userId") Long userId,
            @Param("albumId") Long albumId,
            @Param("before") LocalDate before,
            @Param("favoriteOnly") boolean favoriteOnly,
            Pageable pageable
    );

    @Query("select count(w) from Webtoon w where w.user.id = :userId "
            + "and (:favoriteOnly = false or w.isFavorite = true)")
    long countGallery(@Param("userId") Long userId, @Param("favoriteOnly") boolean favoriteOnly);

    @Query("select count(w) from Webtoon w join AlbumWebtoon aw on aw.webtoon = w "
            + "where w.user.id = :userId and aw.album.id = :albumId "
            + "and (:favoriteOnly = false or w.isFavorite = true)")
    long countGalleryByAlbum(
            @Param("userId") Long userId,
            @Param("albumId") Long albumId,
            @Param("favoriteOnly") boolean favoriteOnly
    );

    /** 이 만화를 담고 있는 앨범 ID 목록 */
    @Query("select aw.album.id from AlbumWebtoon aw where aw.webtoon.id = :webtoonId order by aw.album.id")
    List<Long> findAlbumIdsByWebtoonId(@Param("webtoonId") Long webtoonId);

    /** 이 만화로 올린 스토리 수 (만화를 지울 때 함께 지워지는 스토리를 알리는 데 쓴다) */
    @Query("select count(s) from Story s where s.webtoon.id = :webtoonId")
    long countStoriesByWebtoonId(@Param("webtoonId") Long webtoonId);

    /** 회원탈퇴 시 사용자의 모든 웹툰 조회 */
    List<Webtoon> findByUser_Id(Long userId);

    @Modifying
    @Query("DELETE FROM Webtoon w WHERE w.user.id = :userId")
    int deleteForWithdrawal(@Param("userId") Long userId);
}
