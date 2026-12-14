package com.couponservice.couponservice_v2.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;

// IntegrationTestSupport의 데이터 정리 검증 (테스트 순서 고정)
// 1번이 넣은 데이터가 2번 시작 시 비어 있어야 한다
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DatabaseCleanupTest extends IntegrationTestSupport {

    @Autowired
    DataSource dataSource;

    // 두 테이블이 서로를 참조한다 → 어느 쪽을 먼저 지워도 외래 키 검사를 꺼야 지울 수 있다
    @Test
    @Order(1)
    void insertRowsIntoTablesReferencingEachOther() {
        jdbcTemplate.execute("CREATE TABLE cleanup_probe_a (id BIGINT PRIMARY KEY, b_id BIGINT NULL)");
        jdbcTemplate.execute("""
                CREATE TABLE cleanup_probe_b (
                    id BIGINT PRIMARY KEY,
                    a_id BIGINT NOT NULL,
                    CONSTRAINT fk_cleanup_probe_b_a FOREIGN KEY (a_id) REFERENCES cleanup_probe_a (id)
                )""");
        jdbcTemplate.execute("""
                ALTER TABLE cleanup_probe_a
                    ADD CONSTRAINT fk_cleanup_probe_a_b FOREIGN KEY (b_id) REFERENCES cleanup_probe_b (id)""");
        jdbcTemplate.update("INSERT INTO cleanup_probe_a (id, b_id) VALUES (1, NULL)");
        jdbcTemplate.update("INSERT INTO cleanup_probe_b (id, a_id) VALUES (1, 1)");
        jdbcTemplate.update("UPDATE cleanup_probe_a SET b_id = 1 WHERE id = 1");

        assertThat(countRows("cleanup_probe_a")).isEqualTo(1);
        assertThat(countRows("cleanup_probe_b")).isEqualTo(1);
    }

    @Test
    @Order(2)
    void nextTestStartsWithEmptyTables() {
        assertThat(countRows("cleanup_probe_a")).isZero();
        assertThat(countRows("cleanup_probe_b")).isZero();
    }

    // 외래 키 검사가 꺼진 채 풀에 돌아간 커넥션이 있으면 실패
    // (풀 크기만큼 동시에 빌려서 모든 커넥션을 확인)
    @Test
    @Order(3)
    void noPooledConnectionIsLeftWithForeignKeyChecksOff() throws SQLException {
        int poolSize = dataSource.unwrap(HikariDataSource.class).getMaximumPoolSize();
        List<Connection> borrowed = new ArrayList<>();
        try {
            for (int i = 0; i < poolSize; i++) {
                borrowed.add(dataSource.getConnection());
            }
            for (Connection connection : borrowed) {
                assertThat(foreignKeyChecks(connection)).isEqualTo(1);
            }
        } finally {
            for (Connection connection : borrowed) {
                connection.close();
            }
        }
    }

    // 정리 직후에도 마이그레이션 기록은 남아 있어야 한다 (정리 대상에서 제외)
    @Test
    @Order(4)
    void flywaySchemaHistoryIsNotCleaned() {
        Integer appliedV1 = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = 1", Integer.class);

        assertThat(appliedV1).isEqualTo(1);
    }

    @AfterAll
    void dropProbeTables() {
        jdbcTemplate.execute("ALTER TABLE cleanup_probe_a DROP FOREIGN KEY fk_cleanup_probe_a_b");
        jdbcTemplate.execute("DROP TABLE cleanup_probe_b");
        jdbcTemplate.execute("DROP TABLE cleanup_probe_a");
    }

    private int countRows(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private static int foreignKeyChecks(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT @@FOREIGN_KEY_CHECKS")) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}
