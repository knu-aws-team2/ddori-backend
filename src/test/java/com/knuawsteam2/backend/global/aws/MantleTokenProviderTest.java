package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;

class MantleTokenProviderTest {

    @Test
    void 정적_자격증명으로_오프라인에서_Bedrock_단기_토큰을_생성한다() {
        StaticCredentialsProvider credentialsProvider = StaticCredentialsProvider.create(
                AwsBasicCredentials.create("test-access-key", "test-secret-key"));

        MantleTokenProvider tokenProvider = MantleTokenProvider.fromBedrockGenerator(
                credentialsProvider, Region.AP_SOUTHEAST_2, Duration.ofMinutes(15));

        String token = tokenProvider.getToken();

        assertThat(token).isNotBlank().startsWith("bedrock-api-key-");
    }

    @Test
    void 정적_API_키를_사용할_때_toString에_비밀값이_노출되지_않는다() {
        MantleTokenProvider tokenProvider = MantleTokenProvider.withStaticApiKey("secret-key");

        assertThat(tokenProvider.toString()).doesNotContain("secret-key");
    }
}
