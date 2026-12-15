package com.couponservice.couponservice_v2.global.error;

import lombok.Getter;

// 비즈니스 규칙 위반. GlobalExceptionHandler가 ErrorCode대로 Problem 응답을 만든다
// 원인 예외는 담지 않는다: DB 예외 메시지에는 이메일 같은 입력값이 들어 있다
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.name());
        this.errorCode = errorCode;
    }
}
