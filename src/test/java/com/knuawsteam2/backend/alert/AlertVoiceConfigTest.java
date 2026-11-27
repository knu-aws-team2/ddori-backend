package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.aws.AwsConfig;
import com.knuawsteam2.backend.global.aws.AwsProperties;
import com.knuawsteam2.backend.global.aws.AwsRegionResolver;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.polly.PollyClient;

class AlertVoiceConfigTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(AwsConfig.class, AlertVoiceConfig.class);

    @Test
    void provider가_없으면_합성기_빈이_없다() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(VoiceSynthesizer.class);
        });
    }

    @Test
    void none이면_합성기_빈이_없다() {
        runner.withPropertyValues("alert.voice.provider=none").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(VoiceSynthesizer.class);
        });
    }

    @Test
    void fake면_가짜_합성기가_등록된다() {
        runner.withPropertyValues("alert.voice.provider=fake").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(VoiceSynthesizer.class);
            assertThat(context.getBean(VoiceSynthesizer.class)).isInstanceOf(FakeVoiceSynthesizer.class);
        });
    }

    @Test
    void provider는_대소문자를_가리지_않는다() {
        runner.withPropertyValues("alert.voice.provider=FAKE").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(VoiceSynthesizer.class)).isInstanceOf(FakeVoiceSynthesizer.class);
        });
    }

    @Test
    void polly면_AWS_호출_없이_클라이언트와_합성기가_만들어진다() {
        runner.withPropertyValues("alert.voice.provider=polly", "aws.region=ap-southeast-2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(VoiceSynthesizer.class)).isInstanceOf(PollyVoiceSynthesizer.class);
                    PollyClient client = context.getBean(PollyClient.class);
                    assertThat(client.serviceClientConfiguration().region()).isEqualTo(Region.AP_SOUTHEAST_2);
                    assertThat(context.getBean(VoiceSynthesizer.class).cacheKeyPrefix())
                            .isEqualTo("polly:Seoyeon:generative");
                });
    }

    @Test
    void polly인데_리전을_찾을_수_없으면_기동에_실패한다() {
        AwsRegionResolver missingRegion = new AwsRegionResolver(new AwsProperties(null)) {
            @Override
            public Region resolveRequiredRegion() {
                throw new IllegalStateException("AWS 리전을 찾을 수 없습니다. AWS_REGION");
            }
        };

        runner.withAllowBeanDefinitionOverriding(true)
                .withBean("awsRegionResolver", AwsRegionResolver.class, () -> missingRegion)
                .withPropertyValues("alert.voice.provider=polly")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessageContaining("AWS_REGION");
                });
    }

    @Test
    void 모르는_provider면_기동에_실패한다() {
        runner.withPropertyValues("alert.voice.provider=memory").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(IllegalArgumentException.class);
        });
    }
}
