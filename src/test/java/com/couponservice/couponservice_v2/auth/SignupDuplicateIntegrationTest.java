package com.couponservice.couponservice_v2.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.couponservice.couponservice_v2.member.MemberService;
import com.couponservice.couponservice_v2.support.IntegrationTestSupport;
import com.couponservice.couponservice_v2.support.TestBrowser;
import com.couponservice.couponservice_v2.support.TestBrowser.Response;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.JsonNode;

class SignupDuplicateIntegrationTest extends IntegrationTestSupport {

    private static final String EMAIL = "user@example.com";
    private static final String PASSWORD = "correct-horse-battery";
    // 정규화하면 모두 user@example.com
    private static final List<String> EMAIL_VARIANTS = List.of(
            "user@example.com", "USER@example.com", " user@example.com", "User@Example.Com ", "user@EXAMPLE.COM");

    @Autowired
    MemberService memberService;

    @Test
    void duplicateEmailAfterNormalizationIsRejected() {
        newBrowser().signup(EMAIL, PASSWORD);
        String originalHash = jdbcTemplate.queryForObject("SELECT password_hash FROM member", String.class);

        Response response = newBrowser().signup("  USER@Example.COM ", "another-password");

        assertConflict(response);
        // 기존 계정은 그대로다 (덮어쓰지 않는다)
        assertThat(jdbcTemplate.queryForList("SELECT email, password_hash FROM member"))
                .containsExactly(Map.of("email", EMAIL, "password_hash", originalHash));
    }

    // 불변 조건: 동시에 가입해도 정규화한 이메일당 계정은 1개. 나머지는 500이 아니라 409
    @Test
    void concurrentSignupsCreateExactlyOneAccount() throws Exception {
        int requests = 10;
        // CSRF 토큰은 미리 받아 둔다: 동시에 보내는 것은 가입 POST만
        List<TestBrowser> browsers = new ArrayList<>();
        for (int i = 0; i < requests; i++) {
            TestBrowser browser = newBrowser();
            browser.get("/api/v1/auth/csrf");
            browsers.add(browser);
        }

        List<Response> responses = new ArrayList<>();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(requests)) {
            List<Future<Response>> futures = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                TestBrowser browser = browsers.get(i);
                String email = EMAIL_VARIANTS.get(i % EMAIL_VARIANTS.size());
                futures.add(executor.submit(() -> {
                    start.await();
                    return browser.signup(email, PASSWORD);
                }));
            }
            start.countDown();
            for (Future<Response> future : futures) {
                responses.add(future.get(60, TimeUnit.SECONDS));
            }
        }

        Map<Integer, Long> statusCounts = responses.stream()
                .collect(Collectors.groupingBy(Response::status, Collectors.counting()));
        assertThat(statusCounts).isEqualTo(Map.of(201, 1L, 409, (long) requests - 1));
        responses.stream().filter(response -> response.status() == 409).forEach(this::assertConflict);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member WHERE email = 'user@example.com'", Integer.class)).isOne();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member", Integer.class)).isOne();
    }

    // 중복이 아닌 DB 오류(NOT NULL 위반)는 409로 바뀌지 않는다. API로는 입력 검증에 막혀 만들 수 없어 직접 호출한다
    @Test
    void otherIntegrityViolationIsNotReportedAsDuplicate() {
        assertThatThrownBy(() -> memberService.signup(null, PASSWORD))
                .isExactlyInstanceOf(DataIntegrityViolationException.class);
    }

    private void assertConflict(Response response) {
        assertThat(response.status()).isEqualTo(409);
        assertThat(response.contentType()).isEqualTo("application/problem+json");
        JsonNode body = response.json();
        assertThat(body.path("type").asString()).isEqualTo("about:blank");
        assertThat(body.path("title").asString()).isEqualTo("Conflict");
        assertThat(body.path("status").asInt()).isEqualTo(409);
        assertThat(body.path("code").asString()).isEqualTo("MEMBER_EMAIL_DUPLICATED");
        assertThat(body.path("detail").asString()).isEqualTo("이미 가입된 이메일입니다.");
        assertThat(body.has("errors")).isFalse();
    }
}
