package com.knuawsteam2.backend.push;

import java.security.GeneralSecurityException;
import java.security.Security;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Utils;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
@EnableConfigurationProperties(PushProperties.class)
public class PushConfig {

    @Bean
    WebPushClient webPushClient(PushProperties properties) throws GeneralSecurityException {
        if (!properties.enabled()) {
            log.info("VAPID 키가 설정되지 않아 Web Push 발송을 비활성화합니다.");
            return new NoOpWebPushClient();
        }
        ensureBouncyCastleProvider();
        PushProperties.Vapid vapid = properties.vapid();
        PushService pushService = new PushService(vapid.publicKey(), vapid.privateKey(), vapid.subject());
        if (!Utils.verifyKeyPair(pushService.getPrivateKey(), pushService.getPublicKey())) {
            throw new IllegalStateException("VAPID_PUBLIC_KEY와 VAPID_PRIVATE_KEY가 서로 맞지 않습니다.");
        }
        CloseableHttpClient httpClient = createHttpClient(properties);
        int ttlSeconds = (int) Math.min(Integer.MAX_VALUE, properties.ttl().toSeconds());
        log.info("Web Push 발송을 활성화합니다. subject={}", vapid.subject());
        return new VapidWebPushClient(pushService, httpClient, ttlSeconds);
    }

    static synchronized void ensureBouncyCastleProvider() {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    private static CloseableHttpClient createHttpClient(PushProperties properties) {
        int connectTimeoutMs = (int) Math.min(Integer.MAX_VALUE, properties.connectTimeout().toMillis());
        int readTimeoutMs = (int) Math.min(Integer.MAX_VALUE, properties.readTimeout().toMillis());
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(connectTimeoutMs)
                .setConnectionRequestTimeout(connectTimeoutMs)
                .setSocketTimeout(readTimeoutMs)
                .build();
        PoolingHttpClientConnectionManager connectionManager = new PoolingHttpClientConnectionManager();
        connectionManager.setMaxTotal(20);
        connectionManager.setDefaultMaxPerRoute(10);
        return HttpClients.custom()
                .setConnectionManager(connectionManager)
                .setDefaultRequestConfig(requestConfig)
                .build();
    }
}
