package com.couponservice.couponservice_v2.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.couponservice.couponservice_v2.support.IntegrationTestSupport;
import com.couponservice.couponservice_v2.support.TestBrowser;
import com.couponservice.couponservice_v2.support.TestBrowser.Response;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;

// 불변 조건: 거부된 가입 요청은 member 행을 만들지 않는다
@ExtendWith(OutputCaptureExtension.class)
class SignupValidationIntegrationTest extends IntegrationTestSupport {

    private static final String SIGNUP = "/api/v1/auth/signup";
    private static final String JSON = "application/json";
    private static final String VALID_EMAIL = "user@example.com";
    private static final String VALID_PASSWORD = "correct-horse-battery";

    private static final String EMAIL_REQUIRED = "이메일을 입력해 주세요.";
    private static final String EMAIL_FORMAT = "올바른 이메일 형식이 아닙니다.";
    private static final String EMAIL_SIZE = "이메일은 254자 이하여야 합니다.";
    private static final String PASSWORD_REQUIRED = "비밀번호를 입력해 주세요.";
    private static final String PASSWORD_LENGTH = "비밀번호는 7자 이상, UTF-8 기준 72바이트 이하여야 합니다.";
    private static final String PASSWORD_CHARACTER = "비밀번호에 사용할 수 없는 문자가 있습니다.";
    private static final String UNREADABLE_BODY = "요청 본문을 읽을 수 없습니다.";

    private static final String EMOJI = "😀"; // 😀: 1자, length() 2, 4바이트

    // 최소는 글자(코드포인트) 수, 최대는 UTF-8 바이트 수. 괄호는 단위를 잘못 셌을 때 통과해 버리는 이유
    static Stream<Arguments> rejectedPasswords() {
        return Stream.of(
                arguments("ASCII 6자", "a".repeat(6)),
                arguments("한글 6자, 18바이트 (최소를 바이트로 세면 통과)", "가".repeat(6)),
                arguments("이모지 6개, length() 12 (최소를 length()로 세면 통과)", EMOJI.repeat(6)),
                arguments("ASCII 73바이트", "a".repeat(73)),
                arguments("한글 24자 + a, 73바이트 (최대를 글자 수로 세면 통과)", "가".repeat(24) + "a"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectedPasswords")
    void passwordOutsideLengthIsRejected(String description, String password) {
        Response response = newBrowser().signup(VALID_EMAIL, password);

        assertValidationFailed(response, error("password", PASSWORD_LENGTH));
        assertThat(countMembers()).isZero();
    }

    static Stream<Arguments> acceptedPasswords() {
        return Stream.of(
                arguments("ASCII 7자", "a".repeat(7)),
                arguments("한글 7자, 21바이트", "가".repeat(7)),
                arguments("이모지 7개, 28바이트", EMOJI.repeat(7)),
                arguments("ASCII 72바이트", "a".repeat(72)),
                arguments("한글 24자, 72바이트", "가".repeat(24)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedPasswords")
    void passwordWithinLengthIsAccepted(String description, String password) {
        Response response = newBrowser().signup(VALID_EMAIL, password);

        assertThat(response.status()).isEqualTo(201);
        assertThat(countMembers()).isOne();
    }

    // abcdefg + 짝 없는 서로게이트 = 8자, 8바이트('?'로 대체)라 길이 검사만으로는 통과한다
    @Test
    void passwordWithUnpairedSurrogateIsRejected() {
        Response response = newBrowser().post(SIGNUP, JSON, """
                {"email":"user@example.com","password":"abcdefg\\uD800"}""");

        assertValidationFailed(response, error("password", PASSWORD_CHARACTER));
        assertThat(countMembers()).isZero();
    }

    static Stream<Arguments> rejectedEmails() {
        return Stream.of(
                arguments("빈 문자열", "", EMAIL_REQUIRED),
                arguments("공백만 (정규화 후 빈 문자열)", "   ", EMAIL_REQUIRED),
                arguments("@ 없음", "not-an-email", EMAIL_FORMAT),
                arguments("중간 공백 (@Email과 @Pattern 둘 다 실패, 오류는 하나)", "a b@example.com", EMAIL_FORMAT),
                arguments("따옴표 안의 공백 (@Email은 통과)", "\"a b\"@example.com", EMAIL_FORMAT),
                arguments("폭 없는 공백 U+200B (@Email은 통과)", "ad​min@example.com", EMAIL_FORMAT),
                arguments("전각 공백 U+3000 (@Email은 통과)", "a　b@example.com", EMAIL_FORMAT),
                arguments("NBSP U+00A0 (@Email은 통과)", "a b@example.com", EMAIL_FORMAT),
                arguments("키릴 문자 а U+0430 (@Email은 통과)", "аdmin@example.com", EMAIL_FORMAT),
                arguments("한글 (@Email은 통과)", "한글@example.com", EMAIL_FORMAT),
                arguments("255자 (@Email은 통과)", emailOfLength(255), EMAIL_SIZE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectedEmails")
    void invalidEmailIsRejected(String description, String email, String message) {
        Response response = newBrowser().signup(email, VALID_PASSWORD);

        assertValidationFailed(response, error("email", message));
        assertThat(countMembers()).isZero();
    }

    static Stream<Arguments> acceptedEmails() {
        return Stream.of(
                arguments("254자", emailOfLength(254)),
                arguments("점 없는 도메인 (표준상 유효)", "a@b"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedEmails")
    void validEmailIsAccepted(String description, String email) {
        Response response = newBrowser().signup(email, VALID_PASSWORD);

        assertThat(response.status()).isEqualTo(201);
        assertThat(jdbcTemplate.queryForList("SELECT email FROM member", String.class)).containsExactly(email);
    }

    @Test
    void missingFieldsAreRejected() {
        Response response = newBrowser().post(SIGNUP, JSON, "{}");

        assertValidationFailed(response, error("email", EMAIL_REQUIRED), error("password", PASSWORD_REQUIRED));
        assertThat(countMembers()).isZero();
    }

    static Stream<Arguments> unreadableBodies() {
        return Stream.of(
                arguments("깨진 JSON", "{\"email\":\"user@example.com\",\"password\":"),
                arguments("빈 본문", ""),
                arguments("문자열 자리에 배열", "{\"email\":[\"user@example.com\"],\"password\":\"correct-horse-battery\"}"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableBodies")
    void unreadableBodyIsRejected(String description, String body) {
        Response response = newBrowser().post(SIGNUP, JSON, body);

        assertValidationFailed(response);
        assertThat(response.json().path("detail").asString()).isEqualTo(UNREADABLE_BODY);
        assertThat(countMembers()).isZero();
    }

    @Test
    void rejectedInputIsNotEchoedInResponse() {
        Response response = newBrowser().signup("echo-check@@example.com", "Qz6!pw");

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.body()).doesNotContain("echo-check").doesNotContain("Qz6!pw");
    }

    // 불변 조건: 비밀번호 원문은 로그에 남지 않는다 (AC4). 기본 처리기는 두 경우 모두 WARN 로그에 원문을 남긴다
    @Test
    void rejectedPasswordIsNotLogged(CapturedOutput output) {
        TestBrowser browser = newBrowser();

        Response unquoted = browser.post(SIGNUP, JSON, """
                {"email":"user@example.com","password": UnquotedSecret7}""");
        Response tooShort = browser.signup(VALID_EMAIL, "Qz6!pw");

        assertThat(unquoted.status()).isEqualTo(400);
        assertThat(tooShort.status()).isEqualTo(400);
        assertThat(output.getAll()).doesNotContain("UnquotedSecret7").doesNotContain("Qz6!pw");
    }

    // 415는 /error로 포워드된다. SecurityConfig의 ERROR 디스패치 허용이 없으면 403으로 가려진다
    @Test
    void unsupportedContentTypeIsNotMaskedAsForbidden() {
        Response response = newBrowser().post(SIGNUP, "text/plain", """
                {"email":"user@example.com","password":"correct-horse-battery"}""");

        assertThat(response.status()).isEqualTo(415);
        assertThat(countMembers()).isZero();
    }

    // @Email이 통과시키는 형태로 길이만 맞춘다: 앞부분 64자(상한), 도메인 라벨 63자 이하
    private static String emailOfLength(int length) {
        String local = "a".repeat(64);
        String domain = "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(length - 64 - 1 - 128);
        return local + "@" + domain;
    }

    private static Map<String, String> error(String field, String message) {
        return Map.of("field", field, "message", message);
    }

    @SafeVarargs
    private static void assertValidationFailed(Response response, Map<String, String>... expectedErrors) {
        assertThat(response.status()).isEqualTo(400);
        assertThat(response.contentType()).isEqualTo("application/problem+json");
        JsonNode body = response.json();
        assertThat(body.path("type").asString()).isEqualTo("about:blank");
        assertThat(body.path("title").asString()).isEqualTo("Bad Request");
        assertThat(body.path("status").asInt()).isEqualTo(400);
        assertThat(body.path("code").asString()).isEqualTo("VALIDATION_FAILED");
        assertThat(body.path("errors").isArray()).isTrue();
        List<Map<String, String>> errors = new ArrayList<>();
        body.path("errors").forEach(error -> errors.add(
                error(error.path("field").asString(), error.path("message").asString())));
        assertThat(errors).containsExactlyInAnyOrder(expectedErrors);
    }

    private int countMembers() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member", Integer.class);
    }
}
