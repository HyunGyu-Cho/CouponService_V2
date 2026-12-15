package com.couponservice.couponservice_v2.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.couponservice.couponservice_v2.support.IntegrationTestSupport;
import com.couponservice.couponservice_v2.support.TestBrowser;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;

class SignupIntegrationTest extends IntegrationTestSupport {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    PasswordEncoder passwordEncoder;

    // 앞: 전각 공백(U+3000) + ASCII 공백, 뒤: NBSP(U+00A0). trim()·strip()으로는 다 지워지지 않는 조합
    @Test
    void signupCreatesUserAccountWithNormalizedEmail() {
        TestBrowser.Response response = newBrowser().signup("　 User@Example.COM ", PASSWORD);

        assertThat(response.status()).isEqualTo(201);
        JsonNode body = response.json();
        assertThat(body.path("id").asLong()).isPositive();
        assertThat(body.path("email").asString()).isEqualTo("user@example.com");
        assertThat(body.path("role").asString()).isEqualTo("USER");
        assertThat(jdbcTemplate.queryForList("SELECT id, email, role FROM member"))
                .containsExactly(Map.of("id", body.path("id").asLong(), "email", "user@example.com", "role", "USER"));
    }

    // 불변 조건: DB에는 해시만 저장되고 원문은 어느 컬럼에도 없다
    @Test
    void onlyPasswordHashIsStored() {
        newBrowser().signup("user@example.com", PASSWORD);

        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT * FROM member");
        String passwordHash = (String) row.get("password_hash");
        assertThat(passwordHash).startsWith("{bcrypt}$2");
        assertThat(passwordEncoder.matches(PASSWORD, passwordHash)).isTrue();
        assertThat(row.values()).noneMatch(value -> String.valueOf(value).contains(PASSWORD));
    }

    @Test
    void signupWithoutCsrfTokenIsRejected() {
        TestBrowser.Response response = newBrowser().signupWithoutCsrfToken("user@example.com", PASSWORD);

        assertThat(response.status()).isEqualTo(403);
        assertThat(countMembers()).isZero();
    }

    private int countMembers() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member", Integer.class);
    }
}
