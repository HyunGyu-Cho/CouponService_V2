# Coupon Service — Agent Instructions

## 1. Project Overview

선착순 쿠폰 발급 서비스의 설계, 구현, 테스트, 배포 및 운영을 학습하는 프로젝트다.

핵심 목표는 기능 완성뿐 아니라 Backend, Performance, Infrastructure, Agentic, Harness Engineering 역량을 실제 실험을 통해 확보하는 것이다.

## 2. Technology Stack

- Java 21
- Spring Boot 4.2.0
- Gradle 9.9.3 (Groovy DSL)
- MySQL 8.4
- Spring Web MVC
- Spring Data JPA
- Spring Security
- Jakarta Bean Validation
- Flyway
- Spring Boot Actuator
- Lombok
- JUnit 및 Spring Boot Test
- Docker Compose

Redis와 Kafka는 초기 기술 스택에 포함하지 않는다. 성능 측정과 비용 분석 후 도입 여부를 결정한다.

## 3. Development Principles

- 필요한 기능만 구현하고 불필요한 추상화와 기술 도입을 피한다.
- 설계 및 기술 선택은 개발자가 주도한다.
- API 계약, DB 스키마, 인증·인가 방식, 외부 의존성 변경은 구현 전에 제안하고 승인을 받는다.
- 합의된 작업 범위를 벗어난 코드 수정은 하지 않는다.
- 기존 CouponService V1~V4 및 DonWorry 프로젝트를 변경하지 않는다.
- 보안과 데이터 정합성은 개발 편의성보다 우선한다.

## 4. Agent Workflow

1. 작업 전 요구사항과 관련 코드를 확인한다.
2. 구현 목적, 변경 범위, 주요 선택 사항, 검증 방법을 간단히 제시한다.
3. 중요한 설계 결정이 필요한 경우 개발자의 승인을 받는다.
4. 승인된 범위에서 기능을 구현한다.
5. 테스트 또는 실행 결과를 통해 변경사항을 검증한다.
6. 변경 파일, 검증 결과, 남은 문제를 보고한다.

단순한 오타 수정이나 승인된 설계 내의 작은 구현 변경에는 별도의 승인을 요구하지 않는다.

## 5. Data Integrity & Security

- 동일 이벤트에서 고객당 쿠폰 한 장만 발급한다.
- 쿠폰 재고를 초과하여 발급하지 않는다.
- 쿠폰 발급 성공 여부와 재고 변경은 트랜잭션 정합성을 만족해야 한다.
- 동시성 제어 방식은 구현 전에 비교하고 결정한다.
- 인증·인가 검사를 우회하지 않는다.
- 비밀번호, 토큰, API Key 등의 민감정보를 Git에 커밋하지 않는다.
- DB 스키마 변경은 Flyway로 관리한다.
- JPA의 자동 스키마 수정 기능을 사용하지 않는다.

## 6. Testing & Verification

- 변경사항에 적합한 테스트를 작성한다.
- 기능 구현 후 관련 테스트를 실행한다.
- DB 동작은 실제 SQL과 실행 결과로 검증한다.
- 동시성 관련 기능은 복수 요청 상황을 테스트한다.
- 테스트를 비활성화하거나 삭제하여 실패를 숨기지 않는다.
- 테스트하지 않은 사항을 검증 완료라고 보고하지 않는다.

## 7. Git & Documentation

- 기능 단위로 브랜치와 커밋을 분리한다.
- main 브랜치에는 검증된 변경사항만 반영한다.
- PR에는 변경 목적과 검증 결과를 기록한다.
- 기술 선택 근거는 실제로 중요한 결정에 대해서만 기록한다.
- 개인 학습 내용과 서비스 개발 문서를 구분한다.
- 불필요한 문서 및 중복 문서를 생성하지 않는다.

## 8. Communication

- 사용자에게 한국어로 설명한다.
- 중요한 기술적 판단에는 이유와 대안을 제시한다.
- 오류가 발생하면 로그와 코드에 근거하여 원인을 분석한다.
- 확인되지 않은 사실은 추정이라고 명시한다.
- 기존 코드를 충분히 확인하기 전에 대규모 리팩토링을 제안하지 않는다.