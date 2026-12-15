package com.couponservice.couponservice_v2.global.security;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.authentication.password.CompromisedPasswordChecker;
import org.springframework.security.authentication.password.CompromisedPasswordDecision;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

// HIBP Pwned Passwords 범위 검색 (ADR 0002). SHA-1 앞 5자리만 보내고, 장애 시 fail-open
// 라이브러리 구현은 실패 로그의 URL에 해시 앞 5자리를 남겨서 직접 구현한다
@Slf4j
class HibpCompromisedPasswordChecker implements CompromisedPasswordChecker {

    private static final int PREFIX_LENGTH = 5;
    private static final String USER_AGENT = "CouponService_V2";

    private final RestClient restClient;

    HibpCompromisedPasswordChecker(String baseUrl, Duration connectTimeout, Duration readTimeout) {
        // 기본 RestClient에는 타임아웃이 없다. 읽기 타임아웃은 본문을 다 받을 때까지 적용된다
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.USER_AGENT, USER_AGENT)
                .build();
    }

    @Override
    public CompromisedPasswordDecision check(String password) {
        String hash = sha1Hex(password);
        String prefix = hash.substring(0, PREFIX_LENGTH);
        String suffix = hash.substring(PREFIX_LENGTH);

        String body;
        try {
            body = restClient.get().uri("/range/{prefix}", prefix).retrieve().body(String.class);
        } catch (RestClientException exception) {
            // 예외 메시지에는 요청 URL(해시 앞 5자리)이 들어 있어 클래스 이름만 남긴다
            log.warn("HIBP 호출 실패로 유출 비밀번호 검사를 건너뜀: {} ({})",
                    exception.getClass().getSimpleName(),
                    NestedExceptionUtils.getMostSpecificCause(exception).getClass().getSimpleName());
            return new CompromisedPasswordDecision(false);
        }
        return new CompromisedPasswordDecision(body != null && containsSuffix(body, suffix));
    }

    // 응답 한 줄: "해시 나머지 35자:유출 횟수". 대소문자는 문서에 정해져 있지 않아 맞춰서 비교한다
    private static boolean containsSuffix(String body, String suffix) {
        String expected = suffix + ":";
        return body.lines().anyMatch(line -> line.toUpperCase(Locale.ROOT).startsWith(expected));
    }

    private static String sha1Hex(String password) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
