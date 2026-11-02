package com.pettoon.backend.domain.album.entity;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "albums")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Album extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "cover_image_url", columnDefinition = "TEXT")
    private String coverImageUrl;

    /** 표지로 지정한 만화(webtoons.id). 관계로 매핑하지 않고 ID만 가진다. 삭제 시 비우기는 DB(ON DELETE SET NULL)가 한다. */
    @Column(name = "cover_webtoon_id")
    private Long coverWebtoonId;

    public static Album create(User user, String name) {
        Album album = new Album();
        album.user = user;
        album.name = name;
        return album;
    }

    public void rename(String name) {
        this.name = name;
    }

    public void changeCover(Long webtoonId) {
        this.coverWebtoonId = webtoonId;
    }

    public void clearCover() {
        this.coverWebtoonId = null;
    }
}