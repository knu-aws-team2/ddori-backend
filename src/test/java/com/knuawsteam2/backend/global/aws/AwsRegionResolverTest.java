package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.regions.providers.AwsRegionProvider;

class AwsRegionResolverTest {

    @Test
    void 명시된_리전이_있으면_앞뒤_공백을_제거해_돌려준다() {
        AwsRegionProvider failingProvider = () -> {
            throw new AssertionError("기본 리전 체인이 호출되면 안 된다.");
        };
        AwsRegionResolver resolver = new AwsRegionResolver(new AwsProperties("  ap-southeast-2  "), failingProvider);

        assertThat(resolver.configuredRegion()).contains(Region.AP_SOUTHEAST_2);
        assertThat(resolver.resolveRequiredRegion()).isEqualTo(Region.AP_SOUTHEAST_2);
    }

    @Test
    void 리전이_비어_있으면_기본_리전_체인으로_찾는다() {
        AwsRegionResolver resolver = new AwsRegionResolver(new AwsProperties("   "), () -> Region.AP_NORTHEAST_2);

        assertThat(resolver.configuredRegion()).isEmpty();
        assertThat(resolver.resolveRequiredRegion()).isEqualTo(Region.AP_NORTHEAST_2);
    }

    @Test
    void 어디에도_리전이_없으면_예외가_난다() {
        AwsRegionResolver nullProviderResolver = new AwsRegionResolver(new AwsProperties(null), () -> null);

        assertThatThrownBy(nullProviderResolver::resolveRequiredRegion)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AWS_REGION");

        SdkClientException sdkException = SdkClientException.create("Unable to load region");
        AwsRegionResolver throwingProviderResolver = new AwsRegionResolver(new AwsProperties(""), () -> {
            throw sdkException;
        });

        assertThatThrownBy(throwingProviderResolver::resolveRequiredRegion)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AWS_REGION")
                .hasCause(sdkException);
    }
}
