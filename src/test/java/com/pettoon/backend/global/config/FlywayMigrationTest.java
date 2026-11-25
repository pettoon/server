package com.pettoon.backend.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.Properties;

/**
 * 개발서버(dev 프로파일)의 Flyway 설정과 마이그레이션 파일을 H2에서 확인한다.
 * 설정값은 application-dev.yaml에서 그대로 읽으므로, 그 파일의 baseline 설정이 틀어지면 이 테스트가 실패한다.
 * 실제 개발 DB는 PostgreSQL이라 H2와 같지 않다. 여기서는 설정(baseline), 적용 여부, 다시 실행해도 안전한지를 본다.
 */
class FlywayMigrationTest {

    private DriverManagerDataSource dataSource;
    private JdbcTemplate jdbc;
    private Properties devConfig;

    @BeforeEach
    void setUp() {
        dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:flyway-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(dataSource);

        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-dev.yaml"));
        devConfig = yaml.getObject();
    }

    /**
     * 마이그레이션 적용 전의 개발 DB처럼, 020번까지 반영된 기존 테이블만 있는 상태.
     * stories는 실제 개발 DB와 같다: source_images_private는 직접 만들어 두었고 source_image_urls는 없다.
     * (H2에는 jsonb 타입이 없어, PostgreSQL용 V22 SQL이 그대로 돌도록 같은 이름의 타입을 만들어 둔다)
     */
    private void createExistingTables() {
        jdbc.execute("CREATE DOMAIN IF NOT EXISTS jsonb AS JSON");
        jdbc.execute("CREATE TABLE webtoons (id BIGINT PRIMARY KEY, image_url TEXT NOT NULL)");
        jdbc.execute("CREATE TABLE pets (id BIGINT PRIMARY KEY, profile_image_key VARCHAR(500))");
        jdbc.execute("CREATE TABLE stories (id BIGINT PRIMARY KEY, content VARCHAR(100), "
                + "source_images_private BOOLEAN NOT NULL DEFAULT FALSE)");
        jdbc.update("INSERT INTO webtoons (id, image_url) VALUES (1, 'dev/webtoon-result/1/1/merged.png')");
        jdbc.update("INSERT INTO pets (id, profile_image_key) VALUES (1, 'pets/a.jpg')");
        jdbc.update("INSERT INTO stories (id, content) VALUES (1, '기존 스토리')");
    }

    /** application-dev.yaml의 spring.flyway.* 값으로 Flyway를 만든다. */
    private Flyway flywayFromDevConfig() {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations(devConfig.getProperty("spring.flyway.locations"))
                .baselineOnMigrate(Boolean.parseBoolean(devConfig.getProperty("spring.flyway.baseline-on-migrate")))
                .baselineVersion(devConfig.getProperty("spring.flyway.baseline-version"))
                .load();
    }

    private boolean columnExists(String table, String column) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE LOWER(table_name) = ? AND LOWER(column_name) = ?",
                Integer.class, table, column);
        return count != null && count > 0;
    }

    @Test
    void 개발_프로파일은_Flyway를_켜고_기존_DB를_20번까지_적용된_상태로_본다() {
        assertThat(devConfig.getProperty("spring.flyway.enabled")).isEqualTo("true");
        assertThat(devConfig.getProperty("spring.flyway.baseline-on-migrate")).isEqualTo("true");
        assertThat(devConfig.getProperty("spring.flyway.baseline-version")).isEqualTo("20");
        assertThat(devConfig.getProperty("spring.flyway.locations")).isEqualTo("classpath:db/migration");
    }

    @Test
    void 기본_설정은_Flyway를_끈다() {
        // 로컬·테스트는 H2에 엔티티대로 테이블이 만들어지므로 PostgreSQL용 마이그레이션을 돌리면 안 된다
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yaml"));

        assertThat(yaml.getObject().getProperty("spring.flyway.enabled")).isEqualTo("false");
    }

    @Test
    void 기존_테이블이_있는_DB에_붙이면_baseline_뒤에_21번과_22번을_적용하고_기존_데이터는_그대로다() {
        createExistingTables();

        var result = flywayFromDevConfig().migrate();

        assertThat(result.migrationsExecuted).isEqualTo(2);
        assertThat(columnExists("webtoons", "thumbnail_key")).isTrue();
        assertThat(columnExists("pets", "profile_thumbnail_key")).isTrue();

        // 기존 행은 그대로이고 새 컬럼은 NULL이다 (서버가 시작된 뒤 백필이 채운다)
        Map<String, Object> webtoon = jdbc.queryForMap("SELECT image_url, thumbnail_key FROM webtoons WHERE id = 1");
        assertThat(webtoon.get("IMAGE_URL")).isEqualTo("dev/webtoon-result/1/1/merged.png");
        assertThat(webtoon.get("THUMBNAIL_KEY")).isNull();
        assertThat(jdbc.queryForObject("SELECT profile_thumbnail_key FROM pets WHERE id = 1", String.class)).isNull();

        // V22: 없던 source_image_urls가 생기고, 이미 있던 source_images_private와 기존 행은 그대로다
        assertThat(columnExists("stories", "source_image_urls")).isTrue();
        assertThat(columnExists("stories", "source_images_private")).isTrue();
        assertThat(jdbc.queryForObject("SELECT content FROM stories WHERE id = 1", String.class)).isEqualTo("기존 스토리");
        assertThat(jdbc.queryForObject("SELECT source_images_private FROM stories WHERE id = 1", Boolean.class)).isFalse();
        assertThat(jdbc.queryForObject("SELECT source_image_urls IS NOT NULL FROM stories WHERE id = 1", Boolean.class))
                .as("기존 행도 NOT NULL 기본값으로 채워진다").isTrue();

        // 이력: 20번 baseline, 그다음 21번과 22번 성공
        List<MigrationInfo> applied = List.of(flywayFromDevConfig().info().applied());
        assertThat(applied).extracting(info -> info.getVersion().getVersion()).contains("20", "21", "22");
        for (String version : List.of("21", "22")) {
            MigrationInfo info = applied.stream().filter(i -> version.equals(i.getVersion().getVersion()))
                    .findFirst().orElseThrow();
            assertThat(info.getState()).isEqualTo(MigrationState.SUCCESS);
        }
    }

    @Test
    void 스토리_컬럼이_둘_다_없는_DB에도_22번이_두_컬럼을_만든다() {
        createExistingTables();
        jdbc.execute("ALTER TABLE stories DROP COLUMN source_images_private");

        var result = flywayFromDevConfig().migrate();

        assertThat(result.success).isTrue();
        assertThat(columnExists("stories", "source_image_urls")).isTrue();
        assertThat(columnExists("stories", "source_images_private")).isTrue();
        assertThat(jdbc.queryForObject("SELECT source_images_private FROM stories WHERE id = 1", Boolean.class)).isFalse();
    }

    @Test
    void 서버를_다시_시작해도_마이그레이션을_다시_하지_않는다() {
        createExistingTables();
        flywayFromDevConfig().migrate();

        var again = flywayFromDevConfig().migrate();

        assertThat(again.migrationsExecuted).isZero();
        assertThat(flywayFromDevConfig().info().pending()).isEmpty();
    }

    @Test
    void 이미_수동으로_컬럼을_만든_DB에도_실패하지_않는다() {
        // 021 SQL을 사람이 먼저 실행해 둔 경우(IF NOT EXISTS 덕분에 안전)
        createExistingTables();
        jdbc.execute("ALTER TABLE webtoons ADD COLUMN thumbnail_key TEXT");
        jdbc.execute("ALTER TABLE pets ADD COLUMN profile_thumbnail_key VARCHAR(500)");
        // 022 SQL도 사람이 먼저 실행해 둔 경우 (2026-11-17 개발 DB를 직접 고친 상황)
        jdbc.execute("ALTER TABLE stories ADD COLUMN source_image_urls jsonb NOT NULL DEFAULT '[]'");

        var result = flywayFromDevConfig().migrate();

        assertThat(result.success).isTrue();
        assertThat(columnExists("webtoons", "thumbnail_key")).isTrue();
        assertThat(columnExists("stories", "source_image_urls")).isTrue();
    }

    @Test
    void 마이그레이션_파일은_21번부터_번호가_이어진다() {
        createExistingTables();

        MigrationInfo[] all = flywayFromDevConfig().info().all();

        // baseline 20 이하는 Flyway가 건너뛰는 이력이므로, 파일은 21 이상이어야 한다
        assertThat(all).isNotEmpty();
        assertThat(all).allSatisfy(info -> assertThat(Integer.parseInt(info.getVersion().getVersion()))
                .isGreaterThanOrEqualTo(21));
    }
}
