package com.knuawsteam2.backend.global.aws;

import java.net.http.HttpClient;
import java.util.Objects;
import java.util.function.Supplier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;

/**
 * {@code aws.bedrock.mantle.enabled=true}일 때만 Bedrock Mantle(OpenAI 호환) {@link RestClient}를 등록한다.
 * 기본은 꺼져 있어서 로컬과 테스트는 AWS 없이 뜬다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "aws.bedrock.mantle", name = "enabled", havingValue = "true")
public class MantleClientConfig {

    static String resolveBaseUrl(String configuredBaseUrl, Supplier<Region> regionSupplier) {
        if (configuredBaseUrl != null && !configuredBaseUrl.isBlank()) {
            return configuredBaseUrl.trim();
        }
        Region region = Objects.requireNonNull(regionSupplier.get(), "region");
        return "https://bedrock-mantle." + region.id() + ".api.aws/v1";
    }

    @Bean("mantleRestClient")
    RestClient mantleRestClient(
            AwsBedrockProperties properties,
            AwsRegionResolver regionResolver,
            AwsCredentialsProvider credentialsProvider) {
        AwsBedrockProperties.MantleProperties mantle = properties.mantle();
        boolean hasBaseUrl = mantle.baseUrl() != null && !mantle.baseUrl().isBlank();
        boolean hasStaticApiKey = mantle.apiKey() != null && !mantle.apiKey().isBlank();
        Region resolvedRegion = (!hasBaseUrl || !hasStaticApiKey) ? regionResolver.resolveRequiredRegion() : null;

        String baseUrl = resolveBaseUrl(mantle.baseUrl(), () -> resolvedRegion);
        MantleTokenProvider tokenProvider = hasStaticApiKey
                ? MantleTokenProvider.withStaticApiKey(mantle.apiKey())
                : MantleTokenProvider.fromBedrockGenerator(credentialsProvider, resolvedRegion, mantle.tokenExpiry());

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(new MantleAuthInterceptor(tokenProvider))
                .build();
    }
}
