package com.couponservice.couponservice_v2.support;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.BootstrapWith;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.BeanOverride;

// IntegrationTestSupport 규칙(ADR 0003)을 어기면 실패하는 테스트
// 규칙을 어겨도 다른 테스트는 통과하고 느려지기만 하므로, 여기서 잡는다
class IntegrationTestRulesTest {

    // 검사 대상: 이 프로젝트의 테스트 클래스 (운영 코드 제외)
    private static final JavaClasses TEST_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.ONLY_INCLUDE_TESTS)
            .importPackages("com.couponservice.couponservice_v2");

    // 스프링 테스트 컨텍스트를 만드는 어노테이션(@SpringBootTest, @DataJpaTest 등)은 IntegrationTestSupport에만
    // (이 어노테이션들은 모두 @BootstrapWith가 붙어 있다)
    @Test
    void onlyIntegrationTestSupportCreatesTestContext() {
        classes().that().areMetaAnnotatedWith(BootstrapWith.class)
                .should().be(IntegrationTestSupport.class)
                .because("테스트 설정이 갈라지면 컨텍스트와 MySQL 컨테이너가 늘어난다 (ADR 0003)")
                .check(TEST_CLASSES);
    }

    // 하위 클래스는 캐시 키를 바꾸거나 컨텍스트를 버리는 어노테이션을 쓰지 않는다
    @Test
    void subclassesDoNotChangeTestContext() {
        noClasses().that().areAssignableTo(IntegrationTestSupport.class)
                .and().doNotHaveFullyQualifiedName(IntegrationTestSupport.class.getName())
                .should().beAnnotatedWith(TestPropertySource.class)
                .orShould().beAnnotatedWith(ActiveProfiles.class)
                .orShould().beAnnotatedWith(DirtiesContext.class)
                .orShould().beAnnotatedWith(Import.class)
                .orShould().beMetaAnnotatedWith(BeanOverride.class)
                .because("테스트용 Bean은 IntegrationTestConfiguration에 @Primary로 둔다 (ADR 0003)")
                .check(TEST_CLASSES);
    }

    // @MockitoBean, @MockitoSpyBean, @TestBean 필드 금지 (모두 @BeanOverride가 붙어 있다)
    @Test
    void subclassesDoNotOverrideBeans() {
        noFields().that().areDeclaredInClassesThat().areAssignableTo(IntegrationTestSupport.class)
                .should().beMetaAnnotatedWith(BeanOverride.class)
                .because("가짜 Bean은 IntegrationTestConfiguration에 @Primary로 둔다 (ADR 0003)")
                .check(TEST_CLASSES);
    }

    @Test
    void subclassesDoNotChangeContextFromMethods() {
        noMethods().that().areDeclaredInClassesThat().areAssignableTo(IntegrationTestSupport.class)
                .should().beAnnotatedWith(DynamicPropertySource.class)
                .orShould().beAnnotatedWith(DirtiesContext.class)
                .because("컨텍스트가 늘어나거나 버려진다 (ADR 0003)")
                .check(TEST_CLASSES);
    }

    // 클래스 단위 @Transactional 금지: HTTP 요청은 다른 스레드에서 커밋되어 롤백이 닿지 않는다
    @Test
    void subclassesAreNotTransactional() {
        noClasses().that().areAssignableTo(IntegrationTestSupport.class)
                .should().beAnnotatedWith(org.springframework.transaction.annotation.Transactional.class)
                .orShould().beAnnotatedWith(jakarta.transaction.Transactional.class)
                .because("데이터는 IntegrationTestSupport가 테스트 시작 전에 비운다 (ADR 0003)")
                .check(TEST_CLASSES);
    }
}
