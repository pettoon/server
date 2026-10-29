package com.pettoon.backend.domain.story.entity;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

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

    @Column(name = "content", length = 100)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 20)
    private StoryVisibility visibility;

    public static Story create(
            User user,
            Webtoon webtoon,
            String content,
            StoryVisibility visibility
    ) {
        Story story = new Story();
        story.user = user;
        story.webtoon = webtoon;
        story.content = content;
        story.visibility = visibility;

        return story;
    }


    public void update(String content, StoryVisibility visibility) {
        if (content != null) {
            this.content = content;
        }

        if (visibility != null) {
            this.visibility = visibility;
        }
    }

}