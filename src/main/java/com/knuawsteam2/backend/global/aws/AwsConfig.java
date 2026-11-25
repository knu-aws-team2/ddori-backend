package com.knuawsteam2.backend.global.aws;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;

/**
 * AWS 공통 설정과 리전 해석기, 기본 자격 증명 공급자를 등록한다.
 * 이 설정은 Bean을 만들 때 AWS를 부르지 않아서 로컬과 테스트에서 AWS 없이 뜬다.
 * 리전은 클라이언트 Bean을 만들 때 {@link AwsRegionResolver}로 찾고, 자격 증명은 첫 호출 때 찾는다.
 * 자격 증명 공급자는 지금 Bedrock 클라이언트만 쓴다. SQS와 Scheduler 클라이언트는 각자 SDK 기본 체인을 따로 만든다.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AwsProperties.class)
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
