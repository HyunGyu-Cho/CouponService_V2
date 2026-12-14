package com.couponservice.couponservice_v2;

import static org.assertj.core.api.Assertions.assertThat;

import com.couponservice.couponservice_v2.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;

/**
 * 테스트가 개발 DB가 아닌 테스트 전용 MySQL 8.4에 접속하고, 그 스키마를 Flyway가 만들었는지 확인한다.
 */
class TestDatabaseIsolationTest extends IntegrationTestSupport {

    private static final int DEV_DB_PORT = 3308;
    private static final String DEV_DB_NAME = "coupon_db";

    // 개발 환경의 DB로 연결되어있지 않나 확인하는 검사
    @Test
    void connectsToTestDatabaseNotDevDatabase() {
        String url = jdbcTemplate.execute(
                (ConnectionCallback<String>) connection -> connection.getMetaData().getURL());
        String database = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);

        assertThat(url).doesNotContain(":" + DEV_DB_PORT + "/");
        assertThat(database).isNotEqualTo(DEV_DB_NAME);
    }

    // MySQL 8.4를 쓰고 있는게 맞는지 검사
    @Test
    void usesMySql84() {
        String version = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);

        assertThat(version).startsWith("8.4.");
    }

    @Test
    void schemaIsManagedByFlyway() {
        Integer historyTables = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE() AND table_name = 'flyway_schema_history'
                """, Integer.class);

        assertThat(historyTables).isEqualTo(1);
    }

}
