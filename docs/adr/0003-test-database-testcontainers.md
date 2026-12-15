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

---

## 추가 결정 (#6, 2026-12-14): 테스트 간 데이터 정리와 단일 컨텍스트

위 결정에서 미룬 "같은 실행 안의 테스트 간 데이터 정리 방식"을 정한다.

### 규칙

**1. 통합 테스트는 모두 `IntegrationTestSupport`를 상속한다.**

- 테스트 설정(`@SpringBootTest(webEnvironment = RANDOM_PORT)`, `@Import`)은 이 클래스에만 둔다.
- 다른 테스트 클래스는 `@SpringBootTest`나 `@DataJpaTest` 같은 테스트 컨텍스트 어노테이션을 직접 쓰지 않는다.
- 하위 클래스에서 쓰지 않는 것:
  - `@MockitoBean`, `@MockitoSpyBean`, `@TestBean`, `@TestPropertySource`, `@DynamicPropertySource`
  - `@ActiveProfiles`, `@DirtiesContext`, 추가 `@Import`
  - 클래스 단위 `@Transactional`
- 테스트용 Bean(가짜 구현 등)은 `IntegrationTestConfiguration`에 `@Primary`로 둔다.
- 이 규칙은 `IntegrationTestRulesTest`(ArchUnit)가 검사한다. 어기면 빌드가 실패한다.
  - 추가 의존성: `testImplementation 'com.tngtech.archunit:archunit:1.5.1'` (Spring Boot BOM이 관리하지 않아 버전을 직접 고정)
  - 규칙을 어겨도 다른 테스트는 통과하고 느려지기만 해서, 실행 가능한 검사로 막는다.

**2. 각 테스트는 빈 DB에서 시작한다.**

- 테스트마다 시작 전(`@BeforeEach`)에 모든 테이블을 `DELETE`로 비운다.
- 테이블 목록은 `information_schema`에서 읽는다. `flyway_schema_history`는 제외한다.
- 외래 키 검사는 커넥션 하나를 직접 빌려 그 안에서 끄고, `finally`로 반드시 다시 켠다.

### 근거

**컨텍스트가 늘면 MySQL 컨테이너도 는다.**

- 테스트 컨텍스트는 설정(캐시 키)이 같을 때만 재사용된다. MySQL 컨테이너는 컨텍스트 안의 Bean이다.
- 실측: 테스트 클래스 하나에 쓰이지 않는 속성 하나만 추가해도 컨테이너가 1개 → 2개, 전체 실행이 47초 → 68초로 늘었다.

**테스트 롤백(`@Transactional`)으로는 정리할 수 없다.**

- `RANDOM_PORT` 테스트의 HTTP 요청은 서버 스레드에서 각자 커밋된다. 테스트 쪽 롤백이 닿지 않는다.
- 동시 요청 테스트는 실제 커밋과 제약 조건 충돌을 확인해야 한다.

**외래 키 검사 설정은 커넥션마다 따로 적용된다.**

- 실측: 다른 커넥션에서 끄면 효과가 없었다.
- 실측: `JdbcTemplate`으로 끈 커넥션은 꺼진 채 풀로 돌아갔다. 그대로 두면 이후 요청이 외래 키 위반을 놓쳐, 운영에서 실패할 코드가 테스트에서 통과한다.

### 검토한 대안

- **TRUNCATE** — 실측 결과 행 3개 테이블에서 DELETE보다 테이블당 약 40ms 느렸다(19ms 대 60ms). 장점인 AUTO_INCREMENT 초기화는 테스트가 id 값에 기대지 않으면 필요 없다. 외래 키가 참조하는 테이블은 자식이 비어 있어도 거부한다.
- **테스트 롤백(`@Transactional`)** — 위 근거.
- **테스트 후 정리(`@AfterEach`)** — 동작은 한다. 앞 테스트가 정리를 빠뜨려도 각 테스트가 자기 시작 상태를 보장하도록 "시작 전 정리"를 택했다.
- **컨테이너를 JVM당 1개 static으로 공유** — 컨테이너는 하나가 되지만 컨텍스트가 늘어나는 비용(기동 시간, 커넥션 풀)은 그대로이고, 위의 Bean 방식을 바꿔야 한다.

### 검증

`DatabaseCleanupTest`가 정리 동작을 검증한다. 서로를 외래 키로 참조하는 임시 테이블 두 개를 써서, 정리 순서와 상관없이 외래 키 처리가 필요하게 만들었다.

- 앞 테스트가 넣은 행이 다음 테스트 시작 시 비어 있다.
- 정리 후 풀의 모든 커넥션에서 외래 키 검사가 켜져 있다.
- 뮤테이션 확인(일부러 망가뜨렸을 때 실패하는지):
  - `@BeforeEach` 제거 → 실패
  - 외래 키 검사 끄기 제거 → 실패
  - `finally`의 다시 켜기 제거 → 실패

`IntegrationTestRulesTest`가 규칙 1을 검사한다.

- 뮤테이션 확인: 규칙을 어기는 임시 클래스 15개(직접 `@SpringBootTest`, `@DataJpaTest`, 금지 어노테이션별 하위 클래스)를 만들자 15개 모두 해당 규칙에 걸려 실패했다.
- 검사하지 않는 것: 하위 클래스 안에 중첩 클래스로 둔 `@TestConfiguration`. Spring Boot 문서상 컨텍스트 설정에 추가되므로 컨텍스트를 늘릴 수 있다(실험으로 확인하지 않음). 아직 검사하지 않는다.

미검증:

- `flyway_schema_history` 제외. 아직 마이그레이션이 없어 기록이 0건이라 확인할 수 없다. 첫 마이그레이션이 생기는 #6 1단계에서 검증을 추가한다.
