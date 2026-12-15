package com.couponservice.couponservice_v2.member;

import com.couponservice.couponservice_v2.global.error.BusinessException;
import com.couponservice.couponservice_v2.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.password.CompromisedPasswordChecker;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MemberService {

    // V1__create_member.sql 의 UNIQUE 제약 이름
    private static final String EMAIL_UNIQUE_CONSTRAINT = "uk_member_email";

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final CompromisedPasswordChecker compromisedPasswordChecker;

    // @Transactional을 걸지 않는다: HIBP 호출(외부 HTTP)과 BCrypt 계산 동안 DB 커넥션을 잡지 않기 위해서다
    // INSERT는 save()가 여는 트랜잭션 안에서 실행된다
    public Member signup(String normalizedEmail, String rawPassword) {
        // BCrypt 전에 검사한다: 거부할 비밀번호에 해시 계산을 쓰지 않는다
        if (compromisedPasswordChecker.check(rawPassword).isCompromised()) {
            throw new BusinessException(ErrorCode.PASSWORD_COMPROMISED);
        }
        String passwordHash = passwordEncoder.encode(rawPassword);
        try {
            return memberRepository.save(Member.signup(normalizedEmail, passwordHash));
        } catch (DataIntegrityViolationException exception) {
            // 중복 판정은 미리 조회하지 않고 DB UNIQUE 제약에 맡긴다 (동시 가입도 같은 경로)
            if (isEmailDuplicate(exception)) {
                throw new BusinessException(ErrorCode.MEMBER_EMAIL_DUPLICATED);
            }
            // 다른 DB 오류(NOT NULL 위반 등)는 409로 숨기지 않는다
            throw exception;
        }
    }

    // 제약 이름은 MySQL 버전에 따라 "member.uk_member_email" 또는 "uk_member_email"
    private static boolean isEmailDuplicate(DataIntegrityViolationException exception) {
        return exception.getCause() instanceof ConstraintViolationException violation
                && violation.getKind() == ConstraintKind.UNIQUE
                && violation.getConstraintName() != null
                && violation.getConstraintName().endsWith(EMAIL_UNIQUE_CONSTRAINT);
    }
}
