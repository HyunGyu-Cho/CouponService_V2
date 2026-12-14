package com.couponservice.couponservice_v2.support;

import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 브라우저 하나를 흉내 내는 테스트용 HTTP 클라이언트. 인스턴스마다 쿠키 저장소가 따로 있다
public class TestBrowser {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

    private final URI baseUri;
    private final CookieManager cookieManager = new CookieManager();
    private final HttpClient client;

    TestBrowser(int port) {
        this.baseUri = URI.create("http://localhost:" + port);
        this.client = HttpClient.newBuilder().cookieHandler(cookieManager).build();
    }

    // 프론트엔드 규칙(PRD §9.6): XSRF-TOKEN 쿠키가 없으면 먼저 GET /api/v1/auth/csrf
    public Response signup(String email, String password) {
        return post("/api/v1/auth/signup", Map.of("email", email, "password", password), true);
    }

    public Response signupWithoutCsrfToken(String email, String password) {
        return post("/api/v1/auth/signup", Map.of("email", email, "password", password), false);
    }

    public Response get(String path) {
        return send(HttpRequest.newBuilder(baseUri.resolve(path)).GET());
    }

    public Optional<String> cookie(String name) {
        return cookieManager.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals(name))
                .map(HttpCookie::getValue)
                .findFirst();
    }

    private Response post(String path, Object body, boolean withCsrfToken) {
        HttpRequest.Builder request = HttpRequest.newBuilder(baseUri.resolve(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        if (withCsrfToken) {
            request.header(CSRF_HEADER, csrfToken());
        }
        return send(request);
    }

    private String csrfToken() {
        if (cookie(CSRF_COOKIE).isEmpty()) {
            get("/api/v1/auth/csrf");
        }
        return cookie(CSRF_COOKIE).orElseThrow(() -> new IllegalStateException("XSRF-TOKEN 쿠키를 받지 못했다"));
    }

    private Response send(HttpRequest.Builder request) {
        try {
            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    public record Response(int status, String body) {

        public JsonNode json() {
            return JSON.readTree(body);
        }
    }
}
