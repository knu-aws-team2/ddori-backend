package com.knuawsteam2.backend.global.aws;

import java.util.Objects;
import java.util.Optional;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.regions.providers.AwsRegionProvider;
import software.amazon.awssdk.regions.providers.DefaultAwsRegionProviderChain;

/**
 * {@code aws.region} 설정과 AWS SDK 기본 리전 체인을 순서대로 조회해 리전을 해석한다.
 */
public class AwsRegionResolver {

    private static final String MISSING_REGION_MESSAGE =
            "AWS 리전을 찾을 수 없습니다. aws.region(AWS_REGION) 또는 AWS 기본 리전 설정이 필요합니다.";

    private final AwsProperties awsProperties;
    private final AwsRegionProvider defaultRegionProvider;

    public AwsRegionResolver(AwsProperties awsProperties) {
        this(awsProperties, DefaultAwsRegionProviderChain.builder().build());
    }

    AwsRegionResolver(AwsProperties awsProperties, AwsRegionProvider defaultRegionProvider) {
        this.awsProperties = Objects.requireNonNull(awsProperties, "awsProperties");
        this.defaultRegionProvider = Objects.requireNonNull(defaultRegionProvider, "defaultRegionProvider");
    }

    public Optional<Region> configuredRegion() {
        return awsProperties.configuredRegion();
    }

    public Region resolveRequiredRegion() {
        Optional<Region> configured = configuredRegion();
        if (configured.isPresent()) {
            return configured.get();
        }
        Region resolved;
        try {
            resolved = defaultRegionProvider.getRegion();
        } catch (SdkClientException e) {
            throw new IllegalStateException(MISSING_REGION_MESSAGE, e);
        }
        if (resolved == null) {
            throw new IllegalStateException(MISSING_REGION_MESSAGE);
        }
        return resolved;
    }
}
