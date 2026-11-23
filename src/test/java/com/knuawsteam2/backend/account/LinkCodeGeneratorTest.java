package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LinkCodeGeneratorTest {

    LinkCodeGenerator generator = new LinkCodeGenerator();

    @Test
    void 항상_6자리_숫자를_만든다() {
        for (int i = 0; i < 1_000; i++) {
            assertThat(generator.generate()).matches("^\\d{6}$");
        }
    }
}
