package com.pettoon.backend.domain.common.repository;

import com.pettoon.backend.domain.common.entity.CommonCodeGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface CommonCodeGroupRepository extends JpaRepository<CommonCodeGroup, Long> {

    List<CommonCodeGroup> findByActiveTrueOrderByIdAsc();

    List<CommonCodeGroup> findByActiveTrueAndGroupCodeInOrderByIdAsc(Collection<String> groupCodes);

}
