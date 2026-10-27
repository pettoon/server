
package com.pettoon.backend.domain.webtoon.entity;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "webtoons",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_webtoons_user_record_date",
                columnNames = {"user_id", "record_date"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Webtoon extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "generation_id", nullable = false, unique = true)
    private WebtoonGeneration generation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "image_url", nullable = false, columnDefinition = "TEXT")
    private String imageUrl;

    @Column(name = "title", length = 200)
    private String title;

    @Column(name = "content", length = 100)
    private String content;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "hashtags", nullable = false)
    private List<String> hashtags = new ArrayList<>();

    @Column(name = "record_date", nullable = false)
    private LocalDate recordDate;

    @Column(name = "is_favorite", nullable = false)
    private boolean isFavorite = false;

    public void updateContent(String content) {
        this.content = content;
    }

    public void changeFavorite(boolean favorite) {
        this.isFavorite = favorite;
    }
}
