package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.aws.AwsRegionResolver;
import java.util.Locale;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.services.polly.PollyClient;
import software.amazon.awssdk.services.polly.PollyClientBuilder;

/**
 * {@code alert.voice.provider} 값에 따라 음성 합성기를 고른다. {@code none}(기본)이면 Bean이 없고 음성 API는 503이다.
 * 설정 검증(대소문자, 잘못된 값)은 {@link AlertVoiceProperties}가 맡아서 기동 때 실패한다.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AlertVoiceProperties.class)
public class AlertVoiceConfig {

    @Bean
    @Conditional(FakeProvider.class)
    FakeVoiceSynthesizer fakeVoiceSynthesizer() {
        return new FakeVoiceSynthesizer();
    }

    @Bean
    @Conditional(PollyProvider.class)
    PollyClient pollyClient(
            AlertVoiceProperties properties,
            AwsRegionResolver regionResolver,
            AwsCredentialsProvider credentialsProvider) {
        PollyClientBuilder builder = PollyClient.builder()
                .credentialsProvider(credentialsProvider)
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .apiCallAttemptTimeout(properties.attemptTimeout())
                        .apiCallTimeout(properties.totalTimeout())
                        .build());
        builder.region(regionResolver.resolveRequiredRegion());
        return builder.build();
    }

    @Bean
    @Conditional(PollyProvider.class)
    PollyVoiceSynthesizer pollyVoiceSynthesizer(PollyClient pollyClient, AlertVoiceProperties properties) {
        return new PollyVoiceSynthesizer(pollyClient, properties.voiceId(), properties.engine());
    }

    /** provider 값은 대소문자를 가리지 않는다. 잘못된 값은 {@link AlertVoiceProperties}가 기동 때 막는다. */
    private static boolean providerIs(ConditionContext context, String expected) {
        String value = context.getEnvironment().getProperty("alert.voice.provider");
        return value != null && value.trim().toLowerCase(Locale.ROOT).equals(expected);
    }

    static class FakeProvider implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return providerIs(context, "fake");
        }
    }

    static class PollyProvider implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return providerIs(context, "polly");
        }
    }
}
