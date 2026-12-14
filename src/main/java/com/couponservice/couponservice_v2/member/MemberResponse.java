package com.couponservice.couponservice_v2.member;

// docs/api/member.yaml 의 Member 스키마
public record MemberResponse(Long id, String email, Role role) {

    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getEmail(), member.getRole());
    }
}
