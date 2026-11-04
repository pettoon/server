package com.pettoon.backend.domain.photo.repository;

import com.pettoon.backend.domain.photo.entity.Photo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PhotoRepository extends JpaRepository<Photo, Long> {

    /** 회원탈퇴 시 사진 파일 키 수집 */
    List<Photo> findByUser_Id(Long userId);

    /** 회원탈퇴 시 사진 데이터 삭제 */
    void deleteByUser_Id(Long userId);
}