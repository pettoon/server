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

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
