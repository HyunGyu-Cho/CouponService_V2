package com.couponservice.couponservice_v2.member;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;

    // @Transactional을 걸지 않는다: BCrypt 계산(느린 해시) 동안 DB 커넥션을 잡지 않기 위해서다
    // INSERT는 save()가 여는 트랜잭션 안에서 실행된다
    public Member signup(String normalizedEmail, String rawPassword) {
        String passwordHash = passwordEncoder.encode(rawPassword);
        return memberRepository.save(Member.signup(normalizedEmail, passwordHash));
    }
}
