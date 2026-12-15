package com.couponservice.couponservice_v2.member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// created_at은 DB 기본값으로 채우고 매핑하지 않는다
@Entity
@Table(name = "member")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 정규화된 이메일 (EmailNormalizer)
    @Column(nullable = false, length = 254)
    private String email;

    // {bcrypt}로 시작하는 해시. 원문은 저장하지 않는다
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    private Member(String email, String passwordHash, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    // 공개 회원가입: 권한은 항상 USER (호출하는 쪽이 정할 수 없다)
    public static Member signup(String normalizedEmail, String passwordHash) {
        return new Member(normalizedEmail, passwordHash, Role.USER);
    }
}
