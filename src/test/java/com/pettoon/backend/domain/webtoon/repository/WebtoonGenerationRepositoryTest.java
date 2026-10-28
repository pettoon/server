package com.pettoon.backend.domain.webtoon.repository;

import com.pettoon.backend.support.JdbcTestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

// local 프로파일(application-local.yaml)은 ddl-auto가 none이라, 인메모리 H2에 테이블이 생기도록 지정한다.
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class WebtoonGenerationRepositoryTest {

    private static final LocalDateTime FROM = LocalDateTime.of(2026, 10, 28, 0, 0);
    private static final LocalDateTime TO = LocalDateTime.of(2026, 10, 29, 0, 0);

    @Autowired
    private WebtoonGenerationRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long userId;
    private long otherUserId;

    @BeforeEach
    void setUp() {
        JdbcTestData data = new JdbcTestData(jdbcTemplate);
        data.ensureGenerationTable();

        userId = data.insertUser(900000001L);
        otherUserId = data.insertUser(900000002L);
        long petId = data.insertPet(userId);
        long otherPetId = data.insertPet(otherUserId);

        data.insertGeneration(userId, petId, FROM);                           // 시작 시각 포함
        data.insertGeneration(userId, petId, TO.minusSeconds(1));             // 끝 직전 포함
        data.insertGeneration(userId, petId, TO);                             // 끝 시각은 제외
        data.insertGeneration(userId, petId, FROM.minusSeconds(1));           // 시작 직전은 제외
        data.insertGeneration(userId, petId, null);                           // AI 호출 전에 끝난 건은 제외
        data.insertGeneration(otherUserId, otherPetId, FROM.plusHours(1));    // 남의 건은 제외
    }

    @Test
    void 기간_안에_AI를_호출한_내_건수만_센다() {
        assertThat(repository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(userId, FROM, TO))
                .isEqualTo(2);
        assertThat(repository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                otherUserId, FROM, TO)).isEqualTo(1);
    }

    @Test
    void 서비스_전체_호출_건수는_모든_사용자를_합친다() {
        assertThat(repository.countByAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(FROM, TO)).isEqualTo(3);
    }

    @Test
    void 생성_건은_내_것만_조회된다() {
        Long id = jdbcTemplate.queryForObject(
                "SELECT MIN(id) FROM webtoon_generations WHERE user_id = ?", Long.class, userId);

        assertThat(repository.findByIdAndUser_Id(id, userId)).isPresent();
        assertThat(repository.findByIdAndUser_Id(id, otherUserId)).isEmpty();
    }

    @Test
    void 행을_잠그고_가져오는_조회도_내_것만_돌려준다() {
        Long id = jdbcTemplate.queryForObject(
                "SELECT MIN(id) FROM webtoon_generations WHERE user_id = ?", Long.class, userId);

        assertThat(repository.findByIdAndUserIdForUpdate(id, userId)).isPresent();
        assertThat(repository.findByIdAndUserIdForUpdate(id, otherUserId)).isEmpty();
        assertThat(repository.findByIdForUpdate(id)).isPresent();
        assertThat(repository.findByIdForUpdate(999_999L)).isEmpty();
    }

    @Test
    void 컷_수정_건은_부모_기준으로_찾는다() {
        JdbcTestData data = new JdbcTestData(jdbcTemplate);
        long petId = jdbcTemplate.queryForObject("SELECT id FROM pets WHERE user_id = ?", Long.class, userId);
        long parentId = jdbcTemplate.queryForObject(
                "SELECT MIN(id) FROM webtoon_generations WHERE user_id = ?", Long.class, userId);
        assertThat(repository.existsByParent_IdAndKind(parentId, "REVISION")).isFalse();

        long revisionId = data.insertRevision(userId, petId, parentId, "m.png", "1.png", "2.png", "3.png");

        assertThat(repository.existsByParent_IdAndKind(parentId, "REVISION")).isTrue();
        assertThat(repository.existsByParent_IdAndKind(parentId, "CREATE")).isFalse();
        assertThat(repository.findByParent_Id(parentId)).extracting("id").containsExactly(revisionId);
        assertThat(repository.findByParent_Id(revisionId)).isEmpty();
    }

    @Test
    void 반려동물은_ID만_읽는다() {
        assertThat(repository.findPetIdByUserId(userId)).isPresent();
        assertThat(repository.findPetIdByUserId(999_999L)).isEmpty();
    }

    @Test
    void 사용자_행을_잠그고_가져온다() {
        assertThat(repository.findUserForUpdate(userId)).isPresent();
        assertThat(repository.findUserForUpdate(999_999L)).isEmpty();
    }

    @Test
    void 오래_PROCESSING으로_남은_건만_찾는다() {
        jdbcTemplate.update("UPDATE webtoon_generations SET status = 'PROCESSING', created_at = ? "
                + "WHERE id = (SELECT MIN(id) FROM webtoon_generations)", FROM.minusMinutes(30));
        jdbcTemplate.update("UPDATE webtoon_generations SET status = 'PROCESSING', created_at = ? "
                + "WHERE id = (SELECT MAX(id) FROM webtoon_generations)", FROM.minusMinutes(1));

        assertThat(repository.findByStatusAndCreatedAtBefore("PROCESSING", FROM.minusMinutes(10)))
                .hasSize(1);
        assertThat(repository.findByStatusAndCreatedAtBefore("PROCESSING", FROM)).hasSize(2);
    }

    @Test
    void 더_넓은_기간이면_경계_밖의_건도_센다() {
        assertThat(repository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                userId, FROM.minusDays(1), TO.plusDays(1))).isEqualTo(4);
    }
}
