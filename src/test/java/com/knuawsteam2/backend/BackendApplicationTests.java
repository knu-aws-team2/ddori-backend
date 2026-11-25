package com.knuawsteam2.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.ai.OpenAiCompatibleClientConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class BackendApplicationTests {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void contextLoads() {
        assertThat(applicationContext.getBeansOfType(BedrockAgentRuntimeClient.class)).isEmpty();
        assertThat(applicationContext.containsBean(OpenAiCompatibleClientConfig.REST_CLIENT_BEAN)).isFalse();
    }

}
