package com.couponservice.couponservice_v2.auth;

import com.couponservice.couponservice_v2.member.EmailNormalizer;
import com.couponservice.couponservice_v2.member.PasswordLength;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        @Email(message = "올바른 이메일 형식이 아닙니다.")
        // ASCII 출력 문자만 (PRD §3): 공백, 보이지 않는 문자, 닮은 글자(키릴 а 등)를 막는다. @Email은 이것들을 통과시킨다
        @Pattern(regexp = "[!-~]*", message = "올바른 이메일 형식이 아닙니다.")
        @Size(max = 254, message = "이메일은 254자 이하여야 합니다.")
        String email,

        @NotNull(message = "비밀번호를 입력해 주세요.")
        @PasswordLength
        String password) {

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
