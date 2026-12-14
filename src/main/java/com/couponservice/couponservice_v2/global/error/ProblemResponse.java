package com.couponservice.couponservice_v2.global.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

// docs/api/common.yaml 의 Problem 스키마
// Spring의 ProblemDetail은 type이 about:blank이면 응답에서 빼므로 쓰지 않는다 (계약에서 type은 필수)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProblemResponse(
        String type,
        String title,
        int status,
        String detail,
        String code,
        List<FieldError> errors) {

    private static final String BLANK_TYPE = "about:blank";

    public static ProblemResponse of(ErrorCode errorCode, String detail, List<FieldError> errors) {
        return new ProblemResponse(BLANK_TYPE, errorCode.getStatus().getReasonPhrase(),
                errorCode.getStatus().value(), detail, errorCode.name(), errors);
    }

    public record FieldError(String field, String message) {
    }
}
