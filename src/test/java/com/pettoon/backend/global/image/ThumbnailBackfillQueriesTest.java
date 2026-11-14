package com.pettoon.backend.global.image;

import static org.assertj.core.api.Assertions.assertThat;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.support.JdbcTestData;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

/** 백필이 쓰는 조회·갱신 쿼리를 H2에서 확인한다. (잘못된 JPQL은 서버가 시작되지 않는 오류가 된다) */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class ThumbnailBackfillQueriesTest {

    @Autowired private WebtoonRepository webtoonRepository;
    @Autowired private PetRepository petRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EntityManager entityManager;

    private long firstWebtoon;     // 축소본 없음
    private long secondWebtoon;    // 축소본 있음
    private long thirdWebtoon;     // 축소본 없음 (다른 사용자)
    private long petWithoutThumb;  // 사진 있고 축소본 없음
    private long petWithThumb;     // 사진 있고 축소본 있음
    private long petWithoutPhoto;  // 사진 없음

    @BeforeEach
    void setUp() {
        JdbcTestData data = new JdbcTestData(jdbcTemplate);
        data.ensureGenerationTable();

        long ownerA = data.insertUser(900000001L);
        long ownerB = data.insertUser(900000002L);
        long ownerC = data.insertUser(900000003L);
        petWithoutThumb = data.insertPet(ownerA);
        petWithThumb = data.insertPet(ownerB);
        petWithoutPhoto = data.insertPet(ownerC);
        jdbcTemplate.update("UPDATE pets SET profile_thumbnail_key = 'dev/pet-profile/test-thumb.jpg' WHERE id = ?",
                petWithThumb);
        jdbcTemplate.update("UPDATE pets SET profile_image_key = NULL WHERE id = ?", petWithoutPhoto);

        firstWebtoon = data.insertWebtoon(ownerA, petWithoutThumb, LocalDate.of(2026, 11, 1), "dev/w/1/merged.png", false);
        secondWebtoon = data.insertWebtoon(ownerA, petWithoutThumb, LocalDate.of(2026, 11, 2), "dev/w/2/merged.png", false);
        thirdWebtoon = data.insertWebtoon(ownerB, petWithThumb, LocalDate.of(2026, 11, 3), "dev/w/3/merged.png", false);
        jdbcTemplate.update("UPDATE webtoons SET thumbnail_key = 'dev/w/2/merged-thumb.jpg' WHERE id = ?", secondWebtoon);
    }

    private String webtoonThumbnailKey(long id) {
        return jdbcTemplate.queryForObject("SELECT thumbnail_key FROM webtoons WHERE id = ?", String.class, id);
    }

    private String petThumbnailKey(long id) {
        return jdbcTemplate.queryForObject("SELECT profile_thumbnail_key FROM pets WHERE id = ?", String.class, id);
    }

    // ---------- 만화 ----------

    @Test
    void 축소본이_없는_만화만_id_순서로_조회한다() {
        List<Webtoon> found = webtoonRepository.findWithoutThumbnail(0L, PageRequest.of(0, 10));

        assertThat(found).extracting(Webtoon::getId).containsExactly(firstWebtoon, thirdWebtoon);
    }

    @Test
    void 마지막_id_이후부터_조회하고_개수를_제한한다() {
        assertThat(webtoonRepository.findWithoutThumbnail(firstWebtoon, PageRequest.of(0, 10)))
                .extracting(Webtoon::getId).containsExactly(thirdWebtoon);
        assertThat(webtoonRepository.findWithoutThumbnail(0L, PageRequest.of(0, 1)))
                .extracting(Webtoon::getId).containsExactly(firstWebtoon);
        assertThat(webtoonRepository.findWithoutThumbnail(thirdWebtoon, PageRequest.of(0, 10))).isEmpty();
    }

    @Test
    void 이미지가_그대로면_축소본_키를_저장하고_다시_하면_바꾸지_않는다() {
        int first = webtoonRepository.setThumbnailKey(firstWebtoon, "dev/w/1/merged.png", "dev/w/1/merged-thumb.jpg");
        entityManager.clear();
        int again = webtoonRepository.setThumbnailKey(firstWebtoon, "dev/w/1/merged.png", "dev/w/1/other-thumb.jpg");

        assertThat(first).isEqualTo(1);
        assertThat(again).isZero();   // 이미 채워졌다
        assertThat(webtoonThumbnailKey(firstWebtoon)).isEqualTo("dev/w/1/merged-thumb.jpg");
    }

    @Test
    void 그_사이_이미지가_바뀌었으면_축소본_키를_저장하지_않는다() {
        int updated = webtoonRepository.setThumbnailKey(firstWebtoon, "dev/w/OLD/merged.png", "dev/w/OLD/merged-thumb.jpg");

        assertThat(updated).isZero();
        assertThat(webtoonThumbnailKey(firstWebtoon)).isNull();
    }

    @Test
    void 이미_축소본이_있는_만화는_덮어쓰지_않는다() {
        int updated = webtoonRepository.setThumbnailKey(secondWebtoon, "dev/w/2/merged.png", "dev/w/2/new-thumb.jpg");

        assertThat(updated).isZero();
        assertThat(webtoonThumbnailKey(secondWebtoon)).isEqualTo("dev/w/2/merged-thumb.jpg");
    }

    @Test
    void 축소본을_채워도_수정_시각은_바뀌지_않는다() {
        Object before = jdbcTemplate.queryForObject("SELECT updated_at FROM webtoons WHERE id = ?",
                java.sql.Timestamp.class, firstWebtoon);

        webtoonRepository.setThumbnailKey(firstWebtoon, "dev/w/1/merged.png", "dev/w/1/merged-thumb.jpg");

        Object after = jdbcTemplate.queryForObject("SELECT updated_at FROM webtoons WHERE id = ?",
                java.sql.Timestamp.class, firstWebtoon);
        assertThat(after).isEqualTo(before);
    }

    // ---------- 프로필 사진 ----------

    @Test
    void 사진은_있고_축소본이_없는_반려동물만_조회한다() {
        List<Pet> found = petRepository.findWithoutProfileThumbnail(0L, PageRequest.of(0, 10));

        assertThat(found).extracting(Pet::getId).containsExactly(petWithoutThumb);
    }

    @Test
    void 프로필_축소본_키는_사진이_그대로이고_비어_있을_때만_저장한다() {
        int stale = petRepository.setProfileThumbnailKey(petWithoutThumb, "dev/pet-profile/OLD.png", "x-thumb.jpg");
        int updated = petRepository.setProfileThumbnailKey(
                petWithoutThumb, "dev/pet-profile/test.png", "dev/pet-profile/test-thumb.jpg");
        entityManager.clear();
        int again = petRepository.setProfileThumbnailKey(
                petWithoutThumb, "dev/pet-profile/test.png", "dev/pet-profile/other-thumb.jpg");

        assertThat(stale).isZero();
        assertThat(updated).isEqualTo(1);
        assertThat(again).isZero();
        assertThat(petThumbnailKey(petWithoutThumb)).isEqualTo("dev/pet-profile/test-thumb.jpg");
    }

    @Test
    void 이미_축소본이_있는_프로필은_덮어쓰지_않는다() {
        int updated = petRepository.setProfileThumbnailKey(
                petWithThumb, "dev/pet-profile/test.png", "dev/pet-profile/new-thumb.jpg");

        assertThat(updated).isZero();
        assertThat(petThumbnailKey(petWithThumb)).isEqualTo("dev/pet-profile/test-thumb.jpg");
    }
}
