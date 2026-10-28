
package com.pettoon.backend.domain.story.entity;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "stories")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Story extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "webtoon_id", nullable = false)
    private Webtoon webtoon;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "source_image_urls", nullable = false)
    private List<String> sourceImageUrls = new ArrayList<>();

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Column(name = "visibility", nullable = false, length = 20)
    private String visibility;

    public static final String PUBLIC = "PUBLIC";
    public static final String FRIENDS = "FRIENDS";

    public static Story create(User user, Webtoon webtoon, List<String> originalImageKeys, String content,
                               String visibility) {
        Story story = new Story();
        story.user = user;
        story.webtoon = webtoon;
        story.sourceImageUrls = new ArrayList<>(originalImageKeys);
        story.content = content;
        story.visibility = visibility;
        return story;
    }

    public void changeWebtoon(Webtoon webtoon) {
        this.webtoon = webtoon;
    }

    public void changeOriginalImages(List<String> originalImageKeys) {
        this.sourceImageUrls = new ArrayList<>(originalImageKeys);
    }

    public void changeContent(String content) {
        this.content = content;
    }

    public void changeVisibility(String visibility) {
        this.visibility = visibility;
    }
}
