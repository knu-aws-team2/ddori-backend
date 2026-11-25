package com.knuawsteam2.backend.global.aws;

import java.util.Optional;
import org.springframework.boot.context.properties.ConfigurationProperties;
import software.amazon.awssdk.regions.Region;

/**
 * AWS 공통 설정. 리전은 환경변수 {@code AWS_REGION}으로 받는다.
 */
@ConfigurationProperties("aws")
public record AwsProperties(String region) {

    public Optional<Region> configuredRegion() {
        if (region == null || region.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(Region.of(region.trim()));
    }
}
