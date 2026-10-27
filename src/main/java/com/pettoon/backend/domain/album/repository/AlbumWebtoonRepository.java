package com.pettoon.backend.domain.album.repository;

import com.pettoon.backend.domain.album.entity.AlbumWebtoon;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface AlbumWebtoonRepository extends JpaRepository<AlbumWebtoon, Long> {

    interface AlbumCount {
        Long getAlbumId();

        long getWebtoonCount();
    }

    interface AlbumCover {
        Long getAlbumId();

        String getImageUrl();
    }

    /** 내 앨범별 담긴 만화 수 */
    @Query("select aw.album.id as albumId, count(aw) as webtoonCount from AlbumWebtoon aw "
            + "where aw.album.user.id = :userId group by aw.album.id")
    List<AlbumCount> countByAlbum(@Param("userId") Long userId);

    /** 내 앨범에 담긴 만화 이미지를 최신 날짜 순으로. 앨범마다 첫 항목이 커버 후보다. */
    @Query("select aw.album.id as albumId, w.imageUrl as imageUrl from AlbumWebtoon aw join aw.webtoon w "
            + "where aw.album.user.id = :userId order by w.recordDate desc")
    List<AlbumCover> findCovers(@Param("userId") Long userId);

    long countByAlbum_Id(Long albumId);

    /** 한 앨범에 담긴 만화 이미지를 최신 날짜 순으로 */
    @Query("select w.imageUrl from AlbumWebtoon aw join aw.webtoon w where aw.album.id = :albumId "
            + "order by w.recordDate desc")
    List<String> findImageUrlsByAlbumId(@Param("albumId") Long albumId, Pageable pageable);

    @Query("select aw.webtoon.id from AlbumWebtoon aw where aw.album.id = :albumId")
    List<Long> findWebtoonIdsByAlbumId(@Param("albumId") Long albumId);

    @Modifying
    @Query("delete from AlbumWebtoon aw where aw.album.id = :albumId")
    void deleteByAlbumId(@Param("albumId") Long albumId);

    @Modifying
    @Query("delete from AlbumWebtoon aw where aw.album.id = :albumId and aw.webtoon.id in :webtoonIds")
    void deleteByAlbumIdAndWebtoonIds(
            @Param("albumId") Long albumId,
            @Param("webtoonIds") Collection<Long> webtoonIds
    );

}
