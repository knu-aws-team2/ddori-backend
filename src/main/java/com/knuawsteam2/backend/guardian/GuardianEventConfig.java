package com.knuawsteam2.backend.guardian;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GuardianEventProperties.class)
public class GuardianEventConfig {
}
