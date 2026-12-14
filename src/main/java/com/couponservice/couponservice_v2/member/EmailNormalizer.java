package com.couponservice.couponservice_v2.member;

import java.util.Locale;

// 이메일 정규화 (PRD §3): 앞뒤 공백 제거 후 소문자 변환. 가입·로그인·실패 집계·관리자 생성이 모두 이 규칙을 쓴다
public final class EmailNormalizer {

    private EmailNormalizer() {
    }

    public static String normalize(String email) {
        if (email == null) {
            return null;
        }
        int start = 0;
        int end = email.length();
        while (start < end && isBlank(email.charAt(start))) {
            start++;
        }
        while (end > start && isBlank(email.charAt(end - 1))) {
            end--;
        }
        // Locale.ROOT: 서버 로케일에 따라 결과가 달라지지 않게 한다 (터키어에서 "I" → "ı")
        return email.substring(start, end).toLowerCase(Locale.ROOT);
    }

    // strip()은 NBSP(U+00A0)를 남기므로 유니코드 공백(isSpaceChar)도 함께 본다
    private static boolean isBlank(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }
}
