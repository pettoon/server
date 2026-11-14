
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

    /** 목록 화면용 축소본의 S3 키. 만들지 못했거나 아직 만들기 전이면 null이고, 그때는 원본(imageUrl)을 쓴다. */
    @Column(name = "thumbnail_key", columnDefinition = "TEXT")
    private String thumbnailKey;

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

    /** 일기 저장(D-4). 이미지는 생성 결과의 합성 원본(S3 키)을 쓰고, 기록 날짜는 생성 건의 날짜를 그대로 쓴다. */
    public static Webtoon create(WebtoonGeneration generation, User user, String imageKey, String content,
                                 List<String> hashtags, LocalDate recordDate) {
        Webtoon webtoon = new Webtoon();
        webtoon.generation = generation;
        webtoon.user = user;
        webtoon.imageUrl = imageKey;
        webtoon.content = content;
        webtoon.hashtags = new ArrayList<>(hashtags);
        webtoon.recordDate = recordDate;
        return webtoon;
    }

    /** 컷 수정(E-2)에서 수정 후를 골랐을 때 합성 이미지를 바꾼다. 이전 이미지의 축소본 키는 더 이상 맞지 않아 비운다. */
    public void changeImage(String imageKey) {
        this.imageUrl = imageKey;
        this.thumbnailKey = null;
    }

    /** 목록용 축소본 키를 저장한다. 만들지 못했으면 null을 넣는다. */
    public void updateThumbnail(String thumbnailKey) {
        this.thumbnailKey = thumbnailKey;
    }

    public void updateContent(String content) {
        this.content = content;
    }

    public void changeFavorite(boolean favorite) {
        this.isFavorite = favorite;
    }
}
