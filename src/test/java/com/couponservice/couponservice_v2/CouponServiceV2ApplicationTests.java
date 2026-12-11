package com.couponservice.couponservice_v2;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CouponServiceV2ApplicationTests {

    @Test
    void contextLoads() {
    }

}
