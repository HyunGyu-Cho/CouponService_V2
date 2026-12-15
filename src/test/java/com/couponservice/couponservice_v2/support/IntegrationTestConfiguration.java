package com.couponservice.couponservice_v2.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.authentication.password.CompromisedPasswordChecker;
import org.springframework.security.authentication.password.CompromisedPasswordDecision;

// 모든 통합 테스트가 함께 쓰는 테스트용 Bean (가짜 구현은 @Primary로 등록)
// 테스트끼리 영향을 주지 않도록 상태를 두지 않는다
@TestConfiguration(proxyBeanMethods = false)
public class IntegrationTestConfiguration {

    // 이 접두사로 시작하는 비밀번호만 유출로 판정한다
    public static final String COMPROMISED_PASSWORD_PREFIX = "pwned!";

    // 실제 HIBP를 호출하지 않는다 (ADR 0002). 운영 Bean도 만들어지지만 주입은 이 Bean이 우선한다
    @Bean
    @Primary
    CompromisedPasswordChecker fakeCompromisedPasswordChecker() {
        return password -> new CompromisedPasswordDecision(
                password != null && password.startsWith(COMPROMISED_PASSWORD_PREFIX));
    }
}
