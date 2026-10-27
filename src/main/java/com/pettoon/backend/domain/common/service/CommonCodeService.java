package com.pettoon.backend.domain.common.service;

import com.pettoon.backend.domain.common.dto.CommonCodeGroupResponse;
import com.pettoon.backend.domain.common.dto.CommonCodeItemResponse;
import com.pettoon.backend.domain.common.dto.CommonCodeListResponse;
import com.pettoon.backend.domain.common.entity.CommonCode;
import com.pettoon.backend.domain.common.entity.CommonCodeGroup;
import com.pettoon.backend.domain.common.repository.CommonCodeGroupRepository;
import com.pettoon.backend.domain.common.repository.CommonCodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommonCodeService {

    private final CommonCodeGroupRepository commonCodeGroupRepository;
    private final CommonCodeRepository commonCodeRepository;

    /**
     * 사용 중인 공통코드를 그룹별로 조회한다.
     *
     * @param groupCodes 조회할 그룹 코드. null이거나 비어 있으면 사용 중인 모든 그룹을 조회한다.
     *                   존재하지 않거나 사용 중이 아닌 그룹 코드는 결과에서 빠진다.
     */
    public CommonCodeListResponse getCodes(List<String> groupCodes) {
        List<String> requested = normalize(groupCodes);

        List<CommonCodeGroup> groups = requested.isEmpty()
                ? commonCodeGroupRepository.findByActiveTrueOrderByIdAsc()
                : commonCodeGroupRepository.findByActiveTrueAndGroupCodeInOrderByIdAsc(requested);

        if (groups.isEmpty()) {
            return new CommonCodeListResponse(List.of());
        }

        List<String> groupCodeList = groups.stream()
                .map(CommonCodeGroup::getGroupCode)
                .toList();

        Map<String, List<CommonCodeItemResponse>> codesByGroup =
                commonCodeRepository
                        .findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(groupCodeList)
                        .stream()
                        .collect(Collectors.groupingBy(
                                CommonCode::getGroupCode,
                                LinkedHashMap::new,
                                Collectors.mapping(CommonCodeItemResponse::from, Collectors.toList())
                        ));

        List<CommonCodeGroupResponse> result = groups.stream()
                .map(group -> new CommonCodeGroupResponse(
                        group.getGroupCode(),
                        group.getGroupName(),
                        codesByGroup.getOrDefault(group.getGroupCode(), List.of())
                ))
                .toList();

        return new CommonCodeListResponse(result);
    }

    private List<String> normalize(List<String> groupCodes) {
        if (groupCodes == null) {
            return List.of();
        }

        return groupCodes.stream()
                .map(String::trim)
                .filter(code -> !code.isEmpty())
                .distinct()
                .toList();
    }
}
