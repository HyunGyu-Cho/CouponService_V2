package com.couponservice.couponservice_v2.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

// 실제 HIBP 대신 127.0.0.1의 가짜 서버로 검사기를 확인한다 (Spring 컨텍스트 없음)
@ExtendWith(OutputCaptureExtension.class)
class HibpCompromisedPasswordCheckerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String HASH = sha1Hex(PASSWORD);
    private static final String PREFIX = HASH.substring(0, 5);
    private static final String SUFFIX = HASH.substring(5);
    private static final String OTHER_SUFFIX = "0".repeat(35);

    // 지연 실험용 짧은 타임아웃. 이 시간 안에 끝나지 않으면 타임아웃이 적용되지 않은 것이다
    private static final Duration SHORT_TIMEOUT = Duration.ofMillis(300);
    private static final Duration MUST_FINISH_WITHIN = Duration.ofSeconds(5);

    private final List<AutoCloseable> resources = new CopyOnWriteArrayList<>();

    @AfterEach
    void closeServers() throws Exception {
        for (AutoCloseable resource : resources) {
            resource.close();
        }
    }

    // k-익명성: 경로에는 해시 앞 5자리만 있고, 원문과 나머지 해시는 요청 어디에도 없다
    @Test
    void sendsOnlyHashPrefix() {
        List<String> requests = new CopyOnWriteArrayList<>();
        String baseUrl = respondingServer(200, OTHER_SUFFIX + ":3\r\n" + SUFFIX + ":42\r\n", requests);

        boolean compromised = checker(baseUrl).check(PASSWORD).isCompromised();

        assertThat(compromised).isTrue();
        assertThat(requests).hasSize(1);
        assertThat(requests.getFirst()).startsWith("GET /range/" + PREFIX + " ")
                .doesNotContain(PASSWORD).doesNotContain(SUFFIX);
    }

    @Test
    void passwordIsNotCompromisedWhenSuffixIsNotListed() {
        String baseUrl = respondingServer(200, OTHER_SUFFIX + ":3\r\n", new CopyOnWriteArrayList<>());

        assertThat(checker(baseUrl).check(PASSWORD).isCompromised()).isFalse();
    }

    // 응답 해시의 대소문자는 HIBP 문서에 정해져 있지 않다
    @Test
    void suffixIsComparedIgnoringCase() {
        String baseUrl = respondingServer(200, SUFFIX.toLowerCase() + ":42\n", new CopyOnWriteArrayList<>());

        assertThat(checker(baseUrl).check(PASSWORD).isCompromised()).isTrue();
    }

    // fail-open (ADR 0002): 오류 응답이면 가입을 막지 않는다
    @ParameterizedTest
    @ValueSource(ints = {429, 500, 503})
    void errorStatusFailsOpen(int status, CapturedOutput output) {
        String baseUrl = respondingServer(status, "error", new CopyOnWriteArrayList<>());

        assertFailsOpenWithSafeWarning(baseUrl, output);
    }

    @Test
    void connectionRefusedFailsOpen(CapturedOutput output) throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }

        assertFailsOpenWithSafeWarning("http://127.0.0.1:" + closedPort, output);
    }

    // 연결은 받고 응답 헤더를 보내지 않는 서버
    @Test
    void stalledResponseHeaderFailsOpenWithinTimeout(CapturedOutput output) throws IOException {
        assertFailsOpenWithSafeWarning(stallingServer(false), output);
    }

    // 헤더와 본문 일부만 보내고 멈추는 서버: 본문을 읽는 동안에도 타임아웃이 적용되어야 한다
    @Test
    void stalledResponseBodyFailsOpenWithinTimeout(CapturedOutput output) throws IOException {
        assertFailsOpenWithSafeWarning(stallingServer(true), output);
    }

    // 불변 조건: 경고 로그에 원문도, 해시 일부도 남지 않는다
    private void assertFailsOpenWithSafeWarning(String baseUrl, CapturedOutput output) {
        boolean compromised = assertTimeoutPreemptively(MUST_FINISH_WITHIN,
                () -> checker(baseUrl).check(PASSWORD).isCompromised());

        assertThat(compromised).isFalse();
        assertThat(output.getAll())
                .contains("WARN").contains("HIBP 호출 실패로 유출 비밀번호 검사를 건너뜀")
                .doesNotContain(PASSWORD).doesNotContain(PREFIX).doesNotContain(SUFFIX);
    }

    private static HibpCompromisedPasswordChecker checker(String baseUrl) {
        return new HibpCompromisedPasswordChecker(baseUrl, SHORT_TIMEOUT, SHORT_TIMEOUT);
    }

    // 요청 줄과 헤더를 기록하고 정해진 응답을 돌려주는 서버
    private String respondingServer(int status, String body, List<String> requests) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                        + exchange.getRequestHeaders());
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            });
            server.start();
            resources.add(() -> server.stop(0));
            return "http://127.0.0.1:" + server.getAddress().getPort();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    // 요청을 읽은 뒤 응답을 끝내지 않는 서버. sendPartialBody면 헤더와 본문 일부까지만 보낸다
    private String stallingServer(boolean sendPartialBody) throws IOException {
        ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        resources.add(server);
        Thread acceptor = new Thread(() -> {
            try {
                while (!server.isClosed()) {
                    Socket socket = server.accept();
                    resources.add(socket);
                    socket.getInputStream().read(new byte[8192]);
                    if (sendPartialBody) {
                        OutputStream out = socket.getOutputStream();
                        out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 1000\r\n\r\n"
                                + OTHER_SUFFIX).getBytes(StandardCharsets.US_ASCII));
                        out.flush();
                    }
                }
            } catch (IOException ignored) {
                // 서버를 닫으면 accept()가 예외로 끝난다
            }
        });
        acceptor.setDaemon(true);
        acceptor.start();
        return "http://127.0.0.1:" + server.getLocalPort();
    }

    private static String sha1Hex(String value) {
        try {
            return HexFormat.of().withUpperCase().formatHex(
                    MessageDigest.getInstance("SHA-1").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
