## CouponService 버전 2

### 테스트 실행

테스트는 Testcontainers로 MySQL 8.4 컨테이너를 띄워 실행한다. Docker가 실행 중이어야 하며, 개발 DB(`compose.yaml`)는 필요 없다.

### CI

`main` 대상 PR마다 GitHub Actions가 `./gradlew build`(컴파일, 테스트, 실행 jar 패키징)를 실행하고, 이미 merge된 Flyway 마이그레이션 파일의 수정·삭제·이름 변경을 막는다. 스키마 변경은 새 마이그레이션 파일로 추가한다.
