-- 회원. email은 애플리케이션에서 정규화(앞뒤 공백 제거, 소문자)한 값을 저장한다.
-- utf8mb4_bin: DB는 정확히 같은 문자열만 중복으로 본다. 정규화 규칙은 애플리케이션 한 곳에만 둔다.
-- role ENUM: 값은 목록 끝에만 추가한다 (중간 삽입·순서 변경은 테이블 재구성이 필요하다).
CREATE TABLE member
(
    id            BIGINT                 NOT NULL AUTO_INCREMENT,
    email         VARCHAR(254)           NOT NULL COLLATE utf8mb4_bin,
    password_hash VARCHAR(255)           NOT NULL,
    role          ENUM ('USER', 'ADMIN') NOT NULL,
    created_at    DATETIME(6)            NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_member_email UNIQUE (email)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;
