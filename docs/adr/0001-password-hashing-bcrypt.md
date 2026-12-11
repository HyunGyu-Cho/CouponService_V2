# ADR 0001: 비밀번호 해시 알고리즘으로 BCrypt 사용

- **상태:** 승인
- **날짜:** 2026-12-11
- **관련:** #4, `docs/prd/authentication.md` §3, §9.4

## 배경

비밀번호는 안전한 단방향 해시로 저장해야 한다(PRD §3). 프로젝트가 사용하는 Spring Security 7.2.0은 BCrypt, Argon2, SCrypt, PBKDF2 인코더를 제공한다.

## 결정

- BCrypt를 사용한다.
- Spring Security의 `DelegatingPasswordEncoder`로 저장해 해시 앞에 알고리즘 식별자(`{bcrypt}`)를 기록한다.
- 비용 계수(strength)는 기본값으로 시작한다.
- 비밀번호 최대 길이를 UTF-8 기준 72바이트로 제한한다.

## 검토한 대안

| 대안 | 채택하지 않은 이유 |
|---|---|
| Argon2 | 입력 길이 제한이 없지만 BouncyCastle 의존성이 필요하다. `Argon2PasswordEncoder`가 `org.bouncycastle` 클래스를 참조하며, 현재 runtimeClasspath에 BouncyCastle이 없다. |
| SHA-256 선해시 후 BCrypt | 72바이트 제한을 피할 수 있지만 직접 만든 암호화 조합이라 인코딩·구현 실수의 위험이 있다. |

## 결과

- Spring Security 7.2.0의 `BCrypt`는 72바이트를 넘는 입력에 예외(`password cannot be more than 72 bytes`)를 던진다. 따라서 입력 검증에서 글자 수가 아닌 UTF-8 바이트 수로 상한을 검사해야 한다.
- 한글처럼 다중 바이트 문자를 포함한 비밀번호의 경계값(72·73바이트) 테스트가 필요하다.
- BCrypt는 의도적으로 느린 해시라 로그인 요청이 몰리면 CPU 부하가 커진다. 부하 테스트에서 측정한 뒤 비용 계수를 조정한다.
- 알고리즘 식별자를 함께 저장하므로, 이후 Argon2 등으로 바꿀 때 기존 해시를 유지한 채 점진적으로 이전할 수 있다.
