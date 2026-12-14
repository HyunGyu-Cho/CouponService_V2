package com.couponservice.couponservice_v2.auth;

import com.couponservice.couponservice_v2.member.EmailNormalizer;

public record SignupRequest(String email, String password) {

    // JSON을 객체로 만들 때 바로 정규화한다 (입력값 검증보다 먼저)
    public SignupRequest {
        email = EmailNormalizer.normalize(email);
    }

    // record 기본 toString은 password를 포함하므로 뺀다 (로그 노출 방지)
    @Override
    public String toString() {
        return "SignupRequest[email=" + email + "]";
    }
}
