package com.pettoon.backend.domain.album.repository;

import com.pettoon.backend.support.JdbcTestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// local 프로파일(application-local.yaml)은 ddl-auto가 none이라, 인메모리 H2에 테이블이 생기도록 지정한다.
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class AlbumRepositoryTest {

    @Autowired
    private AlbumRepository albumRepository;

    @Autowired
    private AlbumWebtoonRepository albumWebtoonRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private JdbcTestData data;
    private long userId;
    private long otherUserId;
    private long albumA;
    private long albumB;
    private long webtoonOld;
    private long webtoonNew;

    @BeforeEach
    void setUp() {
        data = new JdbcTestData(jdbcTemplate);
        data.ensureGenerationTable();

        userId = data.insertUser(900000001L);
        otherUserId = data.insertUser(900000002L);
        long petId = data.insertPet(userId);

        webtoonOld = data.insertWebtoon(userId, petId, LocalDate.of(2026, 10, 1), "w/old.png", false);
        webtoonNew = data.insertWebtoon(userId, petId, LocalDate.of(2026, 10, 20), "w/new.png", false);

        albumA = data.insertAlbum(userId, "A");
        albumB = data.insertAlbum(userId, "B");
        data.insertAlbum(otherUserId, "남의 앨범");

        data.insertAlbumWebtoon(albumA, webtoonOld);
        data.insertAlbumWebtoon(albumA, webtoonNew);
        data.insertAlbumWebtoon(albumB, webtoonOld);
    }

    @Test
    void 내_앨범만_ID로_찾고_존재를_확인한다() {
        assertThat(albumRepository.findByIdAndUser_Id(albumA, userId)).isPresent();
        assertThat(albumRepository.findByIdAndUser_Id(albumA, otherUserId)).isEmpty();
        assertThat(albumRepository.existsByIdAndUser_Id(albumA, userId)).isTrue();
        assertThat(albumRepository.existsByIdAndUser_Id(albumA, otherUserId)).isFalse();
    }

    @Test
    void 앨범_목록은_최근에_만든_순서다() {
        assertThat(albumRepository.findByUser_IdOrderByIdDesc(userId))
                .extracting("name").containsExactly("B", "A");
    }

    @Test
    void 앨범별_만화_수를_센다() {
        List<AlbumWebtoonRepository.AlbumCount> counts = albumWebtoonRepository.countByAlbum(userId);

        assertThat(counts).extracting(AlbumWebtoonRepository.AlbumCount::getAlbumId)
                .containsExactlyInAnyOrder(albumA, albumB);
        assertThat(counts.stream().filter(c -> c.getAlbumId() == albumA).findFirst().orElseThrow()
                .getWebtoonCount()).isEqualTo(2);
        assertThat(albumWebtoonRepository.countByAlbum_Id(albumB)).isEqualTo(1);
    }

    @Test
    void 커버_후보는_최신_날짜_순으로_나온다() {
        List<AlbumWebtoonRepository.AlbumCover> covers = albumWebtoonRepository.findCovers(userId);

        AlbumWebtoonRepository.AlbumCover firstOfAlbumA = covers.stream()
                .filter(c -> c.getAlbumId() == albumA).findFirst().orElseThrow();
        assertThat(firstOfAlbumA.getImageUrl()).isEqualTo("w/new.png");

        assertThat(firstOfAlbumA.getWebtoonId()).isEqualTo(webtoonNew);

        assertThat(albumWebtoonRepository.findCoversByAlbumId(albumA))
                .extracting(AlbumWebtoonRepository.AlbumCover::getWebtoonId)
                .containsExactly(webtoonNew, webtoonOld);
        assertThat(albumWebtoonRepository.findCoversByAlbumId(albumB))
                .extracting(AlbumWebtoonRepository.AlbumCover::getImageUrl)
                .containsExactly("w/old.png");
    }

    @Test
    void 앨범에_담긴_만화인지_확인한다() {
        assertThat(albumWebtoonRepository.existsByAlbum_IdAndWebtoon_Id(albumA, webtoonNew)).isTrue();
        assertThat(albumWebtoonRepository.existsByAlbum_IdAndWebtoon_Id(albumB, webtoonNew)).isFalse();
    }

    @Test
    void 앨범에_담긴_만화_ID를_조회한다() {
        assertThat(albumWebtoonRepository.findWebtoonIdsByAlbumId(albumA))
                .containsExactlyInAnyOrder(webtoonOld, webtoonNew);
    }

    @Test
    void 앨범의_연결을_모두_지우거나_일부만_지운다() {
        albumWebtoonRepository.deleteByAlbumIdAndWebtoonIds(albumA, List.of(webtoonOld));
        assertThat(data.countAlbumWebtoons(albumA)).isEqualTo(1);

        albumWebtoonRepository.deleteByAlbumId(albumA);
        assertThat(data.countAlbumWebtoons(albumA)).isZero();
        // 다른 앨범의 연결은 그대로다
        assertThat(data.countAlbumWebtoons(albumB)).isEqualTo(1);
    }
}
