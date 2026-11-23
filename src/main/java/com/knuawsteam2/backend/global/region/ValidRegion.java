package com.knuawsteam2.backend.global.region;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 지역 목록(regions.json)에 있는 값인지 검사한다. null 과 빈 값은 @NotBlank 가 따로 막으므로 통과시킨다. */
@Documented
@Constraint(validatedBy = ValidRegionValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidRegion {

    String message() default "지역을 목록에서 골라 주세요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
