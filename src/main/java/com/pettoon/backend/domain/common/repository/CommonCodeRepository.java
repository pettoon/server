package com.pettoon.backend.domain.common.repository;

import com.pettoon.backend.domain.common.entity.CommonCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CommonCodeRepository extends JpaRepository<CommonCode, Long> {

    List<CommonCode> findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(
            Collection<String> groupCodes
    );

    /** 사용을 멈춘 코드까지 포함한 그룹의 모든 코드 (이미 저장된 값의 이름을 찾을 때) */
    List<CommonCode> findByGroupCode(String groupCode);

    /** 사용 중인 코드 하나 (예: 그림체 문구를 찾을 때) */
    Optional<CommonCode> findByGroupCodeAndCodeAndActiveTrue(String groupCode, String code);

}
