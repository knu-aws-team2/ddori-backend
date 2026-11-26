package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class QuestionCandidateRequestTest {

    static ValidatorFactory factory;
    static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void 유형별_상한은_요청에서_막지_않고_설정값을_쓰는_서비스가_검사한다() {
        assertThat(validator.validate(new QuestionCandidateRequest(5, 0, 0))).isEmpty();
    }

    @Test
    void 음수는_요청_단계에서_막는다() {
        assertThat(validator.validate(new QuestionCandidateRequest(-1, 0, 0))).hasSize(1);
    }
}
