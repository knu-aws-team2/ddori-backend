package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class TestProfileUsesFakeConverterTest {

    @Autowired
    EasyMessageConverter converter;

    @Test
    void 테스트에서는_외부_호출_없는_가짜_변환기를_쓴다() {
        assertThat(converter).isInstanceOf(FakeEasyMessageConverter.class);
    }
}
