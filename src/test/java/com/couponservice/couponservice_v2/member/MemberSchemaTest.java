package com.couponservice.couponservice_v2.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.couponservice.couponservice_v2.support.IntegrationTestSupport;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;

// V1 마이그레이션이 실제 DB에 의도대로 적용됐는지 SQL로 확인한다
class MemberSchemaTest extends IntegrationTestSupport {

    private static final String INSERT_MEMBER =
            "INSERT INTO member (email, password_hash, role) VALUES (?, '{bcrypt}x', ?)";

    @Test
    void memberTableHasExpectedColumnsAndConstraints() {
        String ddl = jdbcTemplate.queryForObject("SHOW CREATE TABLE member", (rs, row) -> rs.getString(2));
        System.out.println("SHOW CREATE TABLE member\n" + ddl); // 보고용 실행 결과

        assertThat(ddl).contains("UNIQUE KEY `uk_member_email` (`email`)");
        assertThat(column("email"))
                .containsEntry("COLUMN_TYPE", "varchar(254)")
                .containsEntry("COLLATION_NAME", "utf8mb4_bin")
                .containsEntry("IS_NULLABLE", "NO");
        assertThat(column("role"))
                .containsEntry("COLUMN_TYPE", "enum('USER','ADMIN')")
                .containsEntry("IS_NULLABLE", "NO");
    }

    @Test
    void sameEmailIsRejectedByUniqueConstraint() {
        jdbcTemplate.update(INSERT_MEMBER, "user@example.com", "USER");

        assertThatThrownBy(() -> jdbcTemplate.update(INSERT_MEMBER, "user@example.com", "USER"))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("uk_member_email");
        assertThat(countMembers()).isEqualTo(1);
    }

    // DB는 대소문자·악센트를 무시하지 않는다. 같은 이메일로 볼지는 애플리케이션 정규화가 정한다
    @Test
    void emailsDifferingOnlyInCaseOrAccentAreDistinct() {
        jdbcTemplate.update(INSERT_MEMBER, "user@example.com", "USER");
        jdbcTemplate.update(INSERT_MEMBER, "USER@example.com", "USER");
        jdbcTemplate.update(INSERT_MEMBER, "jose@example.com", "USER");
        jdbcTemplate.update(INSERT_MEMBER, "josé@example.com", "USER");

        assertThat(countMembers()).isEqualTo(4);
    }

    @Test
    void unknownRoleIsRejected() {
        assertThatThrownBy(() -> jdbcTemplate.update(INSERT_MEMBER, "user@example.com", "SUPERUSER"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("Data truncated for column 'role'");
        assertThat(countMembers()).isZero();
    }

    @Test
    void createdAtIsFilledByDatabase() {
        jdbcTemplate.update(INSERT_MEMBER, "user@example.com", "USER");

        Integer filled = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member WHERE created_at IS NOT NULL", Integer.class);
        assertThat(filled).isEqualTo(1);
    }

    private Map<String, Object> column(String name) {
        return jdbcTemplate.queryForMap("""
                SELECT COLUMN_TYPE, COLLATION_NAME, IS_NULLABLE FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'member' AND column_name = ?
                """, name);
    }

    private int countMembers() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member", Integer.class);
    }
}
