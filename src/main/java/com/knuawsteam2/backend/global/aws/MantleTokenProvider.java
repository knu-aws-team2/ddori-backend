package com.knuawsteam2.backend.global.aws;

import java.time.Duration;
import java.util.Objects;
import java.util.function.Supplier;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.bedrock.token.BedrockTokenGenerator;

/**
 * Bedrock Mantle 요청에 붙일 Bearer 인증 토큰을 공급한다.
 * 수동 API 키가 있으면 그대로 쓰고, 비어 있으면 요청 시마다 단기 토큰을 생성한다.
 */
public class MantleTokenProvider {

    private static final String MISSING_TOKEN_MESSAGE = "Bedrock Mantle 인증 토큰을 생성할 수 없습니다.";

    private final String staticApiKey;
    private final Supplier<String> dynamicTokenSupplier;

    MantleTokenProvider(String staticApiKey, Supplier<String> dynamicTokenSupplier) {
        if (staticApiKey != null && !staticApiKey.isBlank()) {
            this.staticApiKey = staticApiKey.trim();
            this.dynamicTokenSupplier = null;
        } else {
            this.staticApiKey = null;
            this.dynamicTokenSupplier = Objects.requireNonNull(dynamicTokenSupplier, "dynamicTokenSupplier");
        }
    }

    static MantleTokenProvider withStaticApiKey(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("Bedrock Mantle API 키가 비어 있습니다.");
        }
        return new MantleTokenProvider(apiKey, null);
    }

    static MantleTokenProvider fromBedrockGenerator(
            AwsCredentialsProvider credentialsProvider, Region region, Duration tokenExpiry) {
        Objects.requireNonNull(credentialsProvider, "credentialsProvider");
        Objects.requireNonNull(region, "region");
        Objects.requireNonNull(tokenExpiry, "tokenExpiry");

        BedrockTokenGenerator generator = BedrockTokenGenerator.builder()
                .credentialsProvider(credentialsProvider)
                .region(region)
                .expiry(tokenExpiry)
                .build();
        return new MantleTokenProvider(null, generator::getToken);
    }

    public String getToken() {
        if (staticApiKey != null) {
            return staticApiKey;
        }
        String token = dynamicTokenSupplier.get();
        if (token == null || token.isBlank()) {
            throw new IllegalStateException(MISSING_TOKEN_MESSAGE);
        }
        return token.trim();
    }

    @Override
    public String toString() {
        return "MantleTokenProvider[mode=" + (staticApiKey != null ? "static" : "dynamic") + "]";
    }
}
