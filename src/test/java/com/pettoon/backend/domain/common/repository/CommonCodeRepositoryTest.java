package com.pettoon.backend.domain.common.repository;

import com.pettoon.backend.domain.common.entity.CommonCode;
import com.pettoon.backend.domain.common.entity.CommonCodeGroup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// local 프로파일(application-local.yaml)은 ddl-auto가 none이라, 인메모리 H2에 테이블이 생기도록 지정한다.
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class CommonCodeRepositoryTest {

    @Autowired
    private CommonCodeGroupRepository commonCodeGroupRepository;

    @Autowired
    private CommonCodeRepository commonCodeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        insertGroup("PET_SPECIES", "반려동물 종류", true);
        insertGroup("PET_GENDER", "반려동물 성별", true);
        insertGroup("OLD_GROUP", "사용 안 하는 그룹", false);

        insertCode("PET_SPECIES", "OTHER", "기타", 99, true);
        insertCode("PET_SPECIES", "DOG", "강아지", 1, true);
        insertCode("PET_SPECIES", "CAT", "고양이", 2, true);
        insertCode("PET_SPECIES", "BIRD", "새", 3, false);
        insertCode("PET_GENDER", "FEMALE", "여자", 1, true);
        insertCode("OLD_GROUP", "X", "엑스", 1, true);
    }

    @Test
    void 사용_중인_그룹만_등록_순서로_조회한다() {
        List<CommonCodeGroup> groups = commonCodeGroupRepository.findByActiveTrueOrderByIdAsc();

        assertThat(groups).extracting("groupCode").containsExactly("PET_SPECIES", "PET_GENDER");
    }

    @Test
    void 그룹_코드로_고르면_사용_중인_그룹_중_일치하는_것만_조회한다() {
        List<CommonCodeGroup> groups = commonCodeGroupRepository
                .findByActiveTrueAndGroupCodeInOrderByIdAsc(List.of("PET_GENDER", "OLD_GROUP", "NOPE"));

        assertThat(groups).extracting("groupCode").containsExactly("PET_GENDER");
    }

    @Test
    void 사용_중인_코드만_그룹_코드와_정렬_순서대로_조회한다() {
        List<CommonCode> codes = commonCodeRepository
                .findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(
                        List.of("PET_SPECIES", "PET_GENDER")
                );

        assertThat(codes).extracting("code")
                .containsExactly("FEMALE", "DOG", "CAT", "OTHER");
    }

    @Test
    void 그룹의_모든_코드는_사용을_멈춘_코드도_포함한다() {
        List<CommonCode> codes = commonCodeRepository.findByGroupCode("PET_SPECIES");

        assertThat(codes).extracting("code").containsExactlyInAnyOrder("OTHER", "DOG", "CAT", "BIRD");
    }

    private void insertGroup(String groupCode, String groupName, boolean active) {
        jdbcTemplate.update(
                "INSERT INTO common_code_groups (group_code, group_name, is_active, created_at, updated_at) "
                        + "VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                groupCode, groupName, active
        );
    }

    private void insertCode(String groupCode, String code, String codeName, int sortOrder, boolean active) {
        jdbcTemplate.update(
                "INSERT INTO common_codes (group_code, code, code_name, sort_order, is_active, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                groupCode, code, codeName, sortOrder, active
        );
    }
}
