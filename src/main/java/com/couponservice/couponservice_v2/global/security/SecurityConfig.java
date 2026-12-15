package com.couponservice.couponservice_v2.global.security;

import jakarta.servlet.DispatcherType;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.password.CompromisedPasswordChecker;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    private static final String HIBP_BASE_URL = "https://api.pwnedpasswords.com";
    private static final Duration HIBP_CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration HIBP_READ_TIMEOUT = Duration.ofSeconds(3);

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http
                .authorizeHttpRequests(authorize -> authorize
                        // 예외로 /error에 포워드될 때 인증 검사에 막히면 원래 오류(500 등)가 가려진다
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/signup").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll()
                        .anyRequest().authenticated())
                // PRD §9.6: XSRF-TOKEN 쿠키(HttpOnly 아님) → X-XSRF-TOKEN 헤더
                .csrf(csrf -> csrf.spa())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable);
        return http.build();
    }

    // 새 해시는 BCrypt로 만들고 앞에 {bcrypt}를 붙인다 (ADR 0001)
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    // 유출 비밀번호 검사 (ADR 0002). 최악의 경우 약 5초 뒤 fail-open
    @Bean
    CompromisedPasswordChecker compromisedPasswordChecker() {
        return new HibpCompromisedPasswordChecker(HIBP_BASE_URL, HIBP_CONNECT_TIMEOUT, HIBP_READ_TIMEOUT);
    }
}
