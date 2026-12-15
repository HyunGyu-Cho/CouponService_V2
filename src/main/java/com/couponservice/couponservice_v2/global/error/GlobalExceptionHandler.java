package com.couponservice.couponservice_v2.global.error;

import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// 예외 메시지에 입력값(비밀번호 포함)이 들어 있을 수 있어 응답에 넣지 않고 로그도 남기지 않는다
@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemResponse> handleInvalidArgument(MethodArgumentNotValidException exception) {
        // 한 값이 같은 문구의 검사 두 개에 걸릴 수 있어 (예: @Email과 @Pattern) 중복을 합친다
        List<ProblemResponse.FieldError> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ProblemResponse.FieldError(error.getField(), error.getDefaultMessage()))
                .distinct()
                .toList();
        return problem(ProblemResponse.of(ErrorCode.VALIDATION_FAILED, null, errors));
    }

    // 깨진 JSON, 빈 본문, 타입이 맞지 않는 값
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemResponse> handleUnreadableBody(HttpMessageNotReadableException exception) {
        return problem(ProblemResponse.of(ErrorCode.VALIDATION_FAILED, "요청 본문을 읽을 수 없습니다.", List.of()));
    }

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ProblemResponse> handleBusiness(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        return problem(ProblemResponse.of(errorCode, errorCode.getDetail(), null));
    }

    private ResponseEntity<ProblemResponse> problem(ProblemResponse body) {
        return ResponseEntity.status(body.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body);
    }
}
