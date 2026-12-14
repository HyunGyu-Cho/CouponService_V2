package com.couponservice.couponservice_v2.support;

import org.springframework.boot.test.context.TestConfiguration;

// 모든 통합 테스트가 함께 쓰는 테스트용 Bean (가짜 구현은 @Primary로 등록)
@TestConfiguration(proxyBeanMethods = false)
public class IntegrationTestConfiguration {
}
