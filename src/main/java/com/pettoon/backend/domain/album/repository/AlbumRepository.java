package com.pettoon.backend.domain.album.repository;

import com.pettoon.backend.domain.album.entity.Album;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlbumRepository extends JpaRepository<Album, Long> {

    Optional<Album> findByIdAndUser_Id(Long id, Long userId);

    boolean existsByIdAndUser_Id(Long id, Long userId);

    /** 최근에 만든 앨범부터 */
    List<Album> findByUser_IdOrderByIdDesc(Long userId);

}
