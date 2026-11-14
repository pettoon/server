package com.pettoon.backend.domain.common.entity;

import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "common_codes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_common_codes_group_code",
                columnNames = {"group_code", "code"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommonCode extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // common_code_groups.group_code (연관관계 없이 값만 보관)
    @Column(name = "group_code", nullable = false, length = 30)
    private String groupCode;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "code_name", nullable = false, length = 50)
    private String codeName;

    @Column(name = "description", length = 200)
    private String description;

    // 코드별 부가 값. 그룹마다 뜻이 다르다. 그림체(WEBTOON_STYLE)는 이미지 생성 그림체 문구, 나머지 그룹은 비어 있다.
    @Column(name = "option_value", columnDefinition = "text")
    private String optionValue;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
