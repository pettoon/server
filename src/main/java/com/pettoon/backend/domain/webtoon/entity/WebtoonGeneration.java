
package com.pettoon.backend.domain.webtoon.entity;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Entity
@Table(name = "webtoon_generations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WebtoonGeneration extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @Column(name = "prompt", length = 100)
    private String prompt;

    @Column(name = "style", nullable = false, length = 30)
    private String style;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "source_image_urls", nullable = false, columnDefinition = "jsonb")
    private List<String> sourceImageUrls;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "result_image_url", columnDefinition = "TEXT")
    private String resultImageUrl;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;
}
