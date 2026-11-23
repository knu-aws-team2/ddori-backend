package com.knuawsteam2.backend.global.region;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ValidRegionValidator implements ConstraintValidator<ValidRegion, String> {

    private final RegionCatalog regionCatalog;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // null 과 blank 는 @NotBlank 가 막는다. 같은 필드에서 오류가 두 번 나오지 않게 여기서는 통과시킨다.
        if (value == null || value.isBlank()) {
            return true;
        }
        return regionCatalog.contains(value.trim());
    }
}
