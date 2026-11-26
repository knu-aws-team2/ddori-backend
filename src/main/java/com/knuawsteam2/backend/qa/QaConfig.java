package com.knuawsteam2.backend.qa;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(QaAiProperties.class)
public class QaConfig {}
