package com.couponservice.couponservice_v2.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

// docs/api 의 오류 코드. 필요한 코드만 추가한다
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, null),
    PASSWORD_COMPROMISED(HttpStatus.BAD_REQUEST, "유출된 적이 있는 비밀번호입니다. 다른 비밀번호를 사용해 주세요."),
    MEMBER_EMAIL_DUPLICATED(HttpStatus.CONFLICT, "이미 가입된 이메일입니다.");

    private final HttpStatus status;
    // 응답의 detail. null이면 넣지 않는다
    private final String detail;
}
