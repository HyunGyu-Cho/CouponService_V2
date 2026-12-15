package com.couponservice.couponservice_v2.auth;

import static com.couponservice.couponservice_v2.support.IntegrationTestConfiguration.COMPROMISED_PASSWORD_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;

import com.couponservice.couponservice_v2.support.IntegrationTestSupport;
import com.couponservice.couponservice_v2.support.TestBrowser.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;

// 유출 비밀번호 검사는 IntegrationTestConfiguration의 가짜 구현을 쓴다 (실제 HIBP 호출 없음)
@ExtendWith(OutputCaptureExtension.class)
class SignupCompromisedPasswordIntegrationTest extends IntegrationTestSupport {

    private static final String EMAIL = "user@example.com";
    private static final String COMPROMISED_PASSWORD = COMPROMISED_PASSWORD_PREFIX + "leaked-123";

    // 불변 조건: 유출 비밀번호로는 계정이 만들어지지 않는다
    @Test
    void compromisedPasswordIsRejected() {
        Response response = newBrowser().signup(EMAIL, COMPROMISED_PASSWORD);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.contentType()).isEqualTo("application/problem+json");
        JsonNode body = response.json();
        assertThat(body.path("type").asString()).isEqualTo("about:blank");
        assertThat(body.path("title").asString()).isEqualTo("Bad Request");
        assertThat(body.path("status").asInt()).isEqualTo(400);
        assertThat(body.path("code").asString()).isEqualTo("PASSWORD_COMPROMISED");
        assertThat(body.path("detail").asString()).isEqualTo("유출된 적이 있는 비밀번호입니다. 다른 비밀번호를 사용해 주세요.");
        assertThat(body.has("errors")).isFalse();
        assertThat(countMembers()).isZero();
    }

    // 입력 검증이 먼저다: 6자이면서 유출로 판정되는 값은 길이 오류로 거부된다
    @Test
    void lengthIsValidatedBeforeCompromisedCheck() {
        Response response = newBrowser().signup(EMAIL, COMPROMISED_PASSWORD_PREFIX);

        assertThat(COMPROMISED_PASSWORD_PREFIX).hasSize(6);
        assertThat(response.status()).isEqualTo(400);
        assertThat(response.json().path("code").asString()).isEqualTo("VALIDATION_FAILED");
        assertThat(countMembers()).isZero();
    }

    // 불변 조건: 비밀번호 원문은 로그에 남지 않는다 (AC4)
    @Test
    void compromisedPasswordIsNotLogged(CapturedOutput output) {
        newBrowser().signup(EMAIL, COMPROMISED_PASSWORD);

        assertThat(output.getAll()).doesNotContain(COMPROMISED_PASSWORD);
    }

    private int countMembers() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member", Integer.class);
    }
}
