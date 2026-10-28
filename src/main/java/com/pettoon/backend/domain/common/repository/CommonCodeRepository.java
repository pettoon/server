package com.pettoon.backend.domain.common.repository;

import com.pettoon.backend.domain.common.entity.CommonCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface CommonCodeRepository extends JpaRepository<CommonCode, Long> {

    List<CommonCode> findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(
            Collection<String> groupCodes
    );

    /** 사용을 멈춘 코드까지 포함한 그룹의 모든 코드 (이미 저장된 값의 이름을 찾을 때) */
    List<CommonCode> findByGroupCode(String groupCode);

}
