# ADR 0003: 테스트 DB에 Testcontainers 사용

- **상태:** 승인
- **날짜:** 2026-12-11
- **관련:** #5, `AGENTS.md` §6

## 배경

테스트가 개발 DB(`127.0.0.1:3308/coupon_db`)를 같이 사용했다. 개발 DB 상태에 따라 테스트 결과가 달라질 수 있고, 테스트가 개발 데이터를 바꿀 수 있으며, 개발 DB가 꺼져 있으면 테스트가 실패한다. 결정적 테스트 규칙(`AGENTS.md` §6)을 지키려면 테스트 DB를 분리해야 한다.

## 결정

- 테스트는 Testcontainers로 띄운 `mysql:8.4` 컨테이너를 사용한다. Spring Boot의 `@ServiceConnection`으로 연결 정보를 주입한다(`TestcontainersConfiguration`).
- 추가 의존성(`testImplementation`, 버전은 Spring Boot BOM이 관리): `spring-boot-testcontainers`, `testcontainers-junit-jupiter`, `testcontainers-mysql`
- 테스트 DB 스키마는 애플리케이션과 같은 Flyway 마이그레이션으로 만든다.
- 테스트 클래스패스의 `config/application.yaml`이 datasource를 접속할 수 없는 주소로 덮어쓴다. `TestcontainersConfiguration`을 가져오지 않은 테스트는 개발 DB에 붙지 않고 실패한다.
- 테스트 실행(JVM)마다 새 컨테이너를 쓰므로 실행 간 데이터는 섞이지 않는다. 같은 실행 안의 테스트 간 데이터 정리 방식은 첫 테이블이 생기는 #6에서 정한다.

## 검토한 대안

| 대안 | 채택하지 않은 이유 |
|---|---|
| 개발 DB 컨테이너에 별도 스키마 | 개발 DB와 같은 MySQL 서버를 쓴다. 계정 권한을 추가해야 하고, 이전 실행 데이터가 남아 정리 로직이 필요하다. |
| compose에 테스트용 DB 서비스 추가 | 의존성은 없지만, 테스트 전에 컨테이너를 따로 켜야 하고 컨테이너가 살아 있는 동안 이전 실행 데이터가 남는다. |

## 결과

- 테스트 실행에 Docker가 필요하다. 개발 DB는 필요 없다.
- 테스트 실행 시 컨테이너 기동 시간이 추가된다(이 PC에서 약 15초).
- 테스트에 실제 DB 비밀번호가 필요 없다. 컨테이너 계정은 Testcontainers가 만든다.
- GitHub Actions 등 Docker가 있는 CI 환경에서 같은 방식으로 테스트를 실행할 수 있다.
