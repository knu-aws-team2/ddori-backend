package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AdminStartupBootstrapTest {

    @Autowired
    AdminBootstrap contextBootstrap;

    @Test
    void 기동할_때_테스트_설정의_관리자가_만들어져_있다() {
        // 이미 기동 시 러너가 만들었다면 다시 돌려도 바뀌는 것이 없다.
        assertThat(contextBootstrap.bootstrap()).isEqualTo(AdminBootstrap.Result.UNCHANGED);
    }
}
