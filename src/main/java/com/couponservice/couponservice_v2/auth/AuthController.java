package com.couponservice.couponservice_v2.auth;

import com.couponservice.couponservice_v2.member.MemberResponse;
import com.couponservice.couponservice_v2.member.MemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
class AuthController {

    private final MemberService memberService;

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    MemberResponse signup(@Valid @RequestBody SignupRequest request) {
        return MemberResponse.from(memberService.signup(request.email(), request.password()));
    }

    // Spring Security는 토큰을 꺼내 쓸 때 만든다. 여기서 꺼내야 XSRF-TOKEN 쿠키가 응답에 실린다
    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void issueCsrfToken(CsrfToken csrfToken) {
        csrfToken.getToken();
    }
}
