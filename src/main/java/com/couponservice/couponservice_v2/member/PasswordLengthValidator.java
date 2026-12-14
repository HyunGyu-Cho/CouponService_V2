package com.couponservice.couponservice_v2.member;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;

class PasswordLengthValidator implements ConstraintValidator<PasswordLength, String> {

    private static final int MIN_CHARACTERS = 7;
    // BCrypt 입력 상한 (ADR 0001). 넘으면 encode()가 예외를 던진다
    private static final int MAX_UTF8_BYTES = 72;
    private static final String UNPAIRED_SURROGATE_MESSAGE = "비밀번호에 사용할 수 없는 문자가 있습니다.";

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        if (password == null) {
            return true;
        }
        // 짝 없는 서로게이트는 UTF-8로 바꾸면 '?'가 되어 다른 비밀번호와 같은 해시가 된다
        if (password.codePoints().anyMatch(codePoint -> Character.getType(codePoint) == Character.SURROGATE)) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(UNPAIRED_SURROGATE_MESSAGE).addConstraintViolation();
            return false;
        }
        // 최소는 글자(코드포인트) 수, 최대는 바이트 수: length()는 이모지를 2로 센다
        int characters = password.codePointCount(0, password.length());
        int utf8Bytes = password.getBytes(StandardCharsets.UTF_8).length;
        return characters >= MIN_CHARACTERS && utf8Bytes <= MAX_UTF8_BYTES;
    }
}
