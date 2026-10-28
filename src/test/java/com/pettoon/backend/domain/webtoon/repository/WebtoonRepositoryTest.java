package com.pettoon.backend.domain.webtoon.repository;

import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.support.JdbcTestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

// local 프로파일(application-local.yaml)은 ddl-auto가 none이라, 인메모리 H2에 테이블이 생기도록 지정한다.
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class WebtoonRepositoryTest {

    private static final LocalDate NO_CURSOR = LocalDate.of(9999, 12, 31);
    private static final LocalDate SEP_30 = LocalDate.of(2026, 9, 30);
    private static final LocalDate OCT_1 = LocalDate.of(2026, 10, 1);
    private static final LocalDate OCT_15 = LocalDate.of(2026, 10, 15);
    private static final LocalDate OCT_20 = LocalDate.of(2026, 10, 20);

    @Autowired
    private WebtoonRepository webtoonRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private JdbcTestData data;
    private long userId;
    private long otherUserId;
    private long webtoonSep30;
    private long webtoonOct1;
    private long webtoonOct15;
    private long album1;

    @BeforeEach
    void setUp() {
        data = new JdbcTestData(jdbcTemplate);
        data.ensureGenerationTable();

        userId = data.insertUser(900000001L);
        otherUserId = data.insertUser(900000002L);
        long petId = data.insertPet(userId);
        long otherPetId = data.insertPet(otherUserId);

        // 9/30은 즐겨찾기, 10/1과 10/15는 아님
        webtoonSep30 = data.insertWebtoon(userId, petId, SEP_30, "w/sep30.png", true);
        webtoonOct1 = data.insertWebtoon(userId, petId, OCT_1, "w/oct1.png", false);
        webtoonOct15 = data.insertWebtoon(userId, petId, OCT_15, "w/oct15.png", false);
        data.insertWebtoon(otherUserId, otherPetId, OCT_15, "w/other.png", true);

        album1 = data.insertAlbum(userId, "앨범1");
        long album2 = data.insertAlbum(userId, "앨범2");
        data.insertAlbumWebtoon(album2, webtoonOct15);
        data.insertAlbumWebtoon(album1, webtoonOct15);
        data.insertAlbumWebtoon(album1, webtoonSep30);

        data.insertStory(userId, webtoonOct15);
        data.insertStory(userId, webtoonOct15);
        data.insertStory(userId, webtoonSep30);
    }

    @Test
    void 내_만화만_ID로_찾는다() {
        Optional<Webtoon> mine = webtoonRepository.findByIdAndUser_Id(webtoonOct15, userId);
        Optional<Webtoon> others = webtoonRepository.findByIdAndUser_Id(webtoonOct15, otherUserId);

        assertThat(mine).isPresent();
        assertThat(others).isEmpty();
    }

    @Test
    void 주어진_ID_중_내_만화만_돌려준다() {
        List<Webtoon> result = webtoonRepository.findByIdInAndUser_Id(
                List.of(webtoonSep30, webtoonOct1, 99999L), userId);

        assertThat(result).extracting("id").containsExactlyInAnyOrder(webtoonSep30, webtoonOct1);
    }

    @Test
    void 생성_건으로_저장한_만화를_찾는다() {
        Long generationId = jdbcTemplate.queryForObject(
                "SELECT generation_id FROM webtoons WHERE id = ?", Long.class, webtoonOct1);

        assertThat(webtoonRepository.findByGeneration_Id(generationId)).get().extracting("id").isEqualTo(webtoonOct1);
        assertThat(webtoonRepository.findByGeneration_Id(999_999L)).isEmpty();
    }

    @Test
    void 사용자와_날짜로_만화를_찾는다() {
        assertThat(webtoonRepository.findByUser_IdAndRecordDate(userId, OCT_15)).isPresent();
        assertThat(webtoonRepository.findByUser_IdAndRecordDate(userId, OCT_20)).isEmpty();
    }

    @Test
    void 기간_조회는_양끝을_포함하고_날짜순이며_내_만화만_담는다() {
        List<Webtoon> result = webtoonRepository
                .findByUser_IdAndRecordDateBetweenOrderByRecordDateAsc(userId, OCT_1, OCT_20);

        assertThat(result).extracting("recordDate").containsExactly(OCT_1, OCT_15);
    }

    @Test
    void 전체와_기간_즐겨찾기_개수를_센다() {
        assertThat(webtoonRepository.countByUser_Id(userId)).isEqualTo(3);
        assertThat(webtoonRepository.countByUser_IdAndRecordDateBetween(
                userId, OCT_1, LocalDate.of(2026, 10, 31))).isEqualTo(2);
        assertThat(webtoonRepository.countFavorites(userId)).isEqualTo(1);
    }

    @Test
    void 만화를_담은_앨범_ID를_작은_순서로_조회한다() {
        List<Long> albumIds = webtoonRepository.findAlbumIdsByWebtoonId(webtoonOct15);

        assertThat(albumIds).hasSize(2).isSorted();
    }

    @Test
    void 만화로_올린_스토리_수를_센다() {
        assertThat(webtoonRepository.countStoriesByWebtoonId(webtoonOct15)).isEqualTo(2);
    }

    @Test
    void 갤러리는_최신_날짜_순이고_커서_이전부터_읽는다() {
        List<Webtoon> first = webtoonRepository.findGallery(userId, NO_CURSOR, false, PageRequest.of(0, 2));
        List<Webtoon> next = webtoonRepository.findGallery(userId, OCT_1, false, PageRequest.of(0, 2));

        assertThat(first).extracting("recordDate").containsExactly(OCT_15, OCT_1);
        assertThat(next).extracting("recordDate").containsExactly(SEP_30);
    }

    @Test
    void 갤러리는_즐겨찾기만_고를_수_있다() {
        List<Webtoon> result = webtoonRepository.findGallery(userId, NO_CURSOR, true, PageRequest.of(0, 10));

        assertThat(result).extracting("recordDate").containsExactly(SEP_30);
        assertThat(webtoonRepository.countGallery(userId, true)).isEqualTo(1);
        assertThat(webtoonRepository.countGallery(userId, false)).isEqualTo(3);
    }

    @Test
    void 갤러리는_앨범에_담긴_만화만_고를_수_있다() {
        List<Webtoon> all = webtoonRepository.findGalleryByAlbum(
                userId, album1, NO_CURSOR, false, PageRequest.of(0, 10));
        List<Webtoon> favorites = webtoonRepository.findGalleryByAlbum(
                userId, album1, NO_CURSOR, true, PageRequest.of(0, 10));

        assertThat(all).extracting("recordDate").containsExactly(OCT_15, SEP_30);
        assertThat(favorites).extracting("recordDate").containsExactly(SEP_30);
        assertThat(webtoonRepository.countGalleryByAlbum(userId, album1, false)).isEqualTo(2);
        assertThat(webtoonRepository.countGalleryByAlbum(userId, album1, true)).isEqualTo(1);
    }
}
