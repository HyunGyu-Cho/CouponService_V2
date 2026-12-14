package com.couponservice.couponservice_v2.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

// docs/api/common.yaml 의 오류 코드. 필요한 코드만 추가한다
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST);

    private final HttpStatus status;
}
