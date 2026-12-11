# ADR 0002: 유출 비밀번호 검사에 HIBP Pwned Passwords API 사용

- **상태:** 승인
- **날짜:** 2026-12-11
- **관련:** #4, `docs/prd/authentication.md` §3, §9.5, §10

## 배경

PRD §3은 흔하거나 유출된 비밀번호를 차단하도록 요구한다. 비밀번호 최소 길이 7자를 수용하는 대신 적용하는 보완 대책이기도 하다(PRD §10).

## 결정

- HIBP(Have I Been Pwned) Pwned Passwords API를 사용한다.
- Spring Security 7.2.0의 `CompromisedPasswordChecker` 인터페이스와 `HaveIBeenPwnedRestApiPasswordChecker` 구현체를 사용한다. 새 라이브러리는 추가하지 않는다.
- 비밀번호 SHA-1 해시의 앞 5자리만 전송한다(k-익명성). 비밀번호 원문이나 전체 해시는 외부로 보내지 않는다.
- 회원가입과 관리자 초기 생성 시 검사한다.
- HIBP 장애나 타임아웃 시 가입을 허용하고 경고 로그를 남긴다(fail-open). 로그에는 비밀번호 정보를 포함하지 않는다. 타임아웃 값은 구현 시 정한다.
- 자동화 테스트는 HIBP를 호출하지 않고 가짜 `CompromisedPasswordChecker`를 사용한다.
- 부하 테스트용 회원 데이터는 회원가입 API가 아닌 SQL로 적재한다.

## 검토한 대안

| 대안 | 채택하지 않은 이유 |
|---|---|
| 로컬 흔한 비밀번호 목록 | 네트워크가 필요 없지만, 유출된 비밀번호를 걸러내는 범위가 좁다. 목록 파일의 라이선스와 관리도 필요하다. |
| 로컬 목록과 HIBP 병행 | 현재 단계에는 과하다. 같은 인터페이스를 사용하므로 나중에 추가할 수 있다. |
| 장애 시 가입 차단(fail-closed) | HIBP 장애가 곧 회원가입 장애가 된다. 가입 가용성을 우선한다. |

## 결과

- 외부 서비스(`api.pwnedpasswords.com`)에 의존하며, 서버에서 외부로 나가는 네트워크 연결이 필요하다.
- 회원가입 응답 시간에 외부 호출 지연이 더해진다.
- fail-open으로 인해 HIBP 장애 동안에는 유출된 비밀번호로 가입할 수 있다. 이 위험은 PRD §10에 기록했다.
- `HaveIBeenPwnedRestApiPasswordChecker`가 오류나 타임아웃을 만났을 때의 기본 동작은 아직 확인하지 않았다. 구현 전에 확인하고 fail-open이 되도록 설정한다.
