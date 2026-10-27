package com.pettoon.backend.domain.album.entity;

import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "album_webtoons",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_album_webtoons_album_webtoon",
                columnNames = {"album_id", "webtoon_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlbumWebtoon extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "album_id", nullable = false)
    private Album album;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "webtoon_id", nullable = false)
    private Webtoon webtoon;

    public static AlbumWebtoon of(Album album, Webtoon webtoon) {
        AlbumWebtoon albumWebtoon = new AlbumWebtoon();
        albumWebtoon.album = album;
        albumWebtoon.webtoon = webtoon;
        return albumWebtoon;
    }
}
