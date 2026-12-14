package com.couponservice.couponservice_v2.support;

import com.couponservice.couponservice_v2.TestcontainersConfiguration;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

// 모든 통합 테스트의 부모 클래스 (근거: ADR 0003, 규칙 검사: IntegrationTestRulesTest)
// 하위 클래스에서 금지: @MockitoBean 등 Bean 교체, @TestPropertySource, @DynamicPropertySource,
//                     @ActiveProfiles, @DirtiesContext, 추가 @Import, 클래스 단위 @Transactional
// 테스트용 Bean은 IntegrationTestConfiguration에 @Primary로 둔다
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, IntegrationTestConfiguration.class})
public abstract class IntegrationTestSupport {

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @LocalServerPort
    private int port;

    // 쿠키 저장소가 비어 있는 새 브라우저
    protected TestBrowser newBrowser() {
        return new TestBrowser(port);
    }

    // 테스트마다 시작 전에 모든 테이블을 비운다 (flyway_schema_history 제외)
    @BeforeEach
    protected final void deleteAllTableData() {
        // 테이블 목록 구하기 (""" 여러 줄 문자열 """)
        List<String> tables = jdbcTemplate.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'
                  AND table_name <> 'flyway_schema_history'
                """, String.class);

        // 외래 키 검사 설정은 커넥션마다 따로라서, 한 커넥션 안에서 끄고 finally로 반드시 다시 켠다
        // jdbcTemplate아, Connecdtion 하나 빌려서 connection 이라는 이름으로 이 안의 코드에 넘겨줘.
        // 끝나면 네가 알아서 돌려놔
        // ConnectionCallback<Void> -> 이 람다는 커넥션을 받아서 일하는 종류이고, 반환값은 없는 것을 알려준다
        jdbcTemplate.execute((ConnectionCallback<Void>)
                // 람다함수: 커넥션을 받으면 할 일 정의
                connection -> {
            // Statement: 커넥션 위에서 SQL을 보내는 도구
            try (Statement statement = connection.createStatement()) {
                // 외래키 검사 끄기
                statement.execute("SET FOREIGN_KEY_CHECKS = 0");
                try {
                    for (String table : tables) {
                        // 테이블 목록 하나씩 꺼내서 DELETE FROM 테이블이름
                        statement.executeUpdate("DELETE FROM `" + table + "`");
                    }
                } finally {
                    // 외래키 검사 다시 켜기
                    statement.execute("SET FOREIGN_KEY_CHECKS = 1");
                }
            }
            return null;
        });
    }
}
