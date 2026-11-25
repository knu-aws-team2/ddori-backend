package com.knuawsteam2.backend.global.aws;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;

/**
 * AWS 공통 설정과 리전 해석기, 기본 자격 증명 공급자를 등록한다.
 * 자격 증명과 리전은 실제 호출 시점에 지연 평가되므로 로컬과 테스트에서 AWS 없이 뜬다.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({AwsProperties.class, AwsBedrockProperties.class})
public class AwsConfig {

    @Bean
    AwsRegionResolver awsRegionResolver(AwsProperties awsProperties) {
        return new AwsRegionResolver(awsProperties);
    }

    @Bean
    AwsCredentialsProvider awsCredentialsProvider() {
        return DefaultCredentialsProvider.builder().build();
    }
}
