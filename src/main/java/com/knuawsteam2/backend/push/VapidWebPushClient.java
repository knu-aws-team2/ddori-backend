package com.knuawsteam2.backend.push;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Urgency;
import nl.martijndwars.webpush.Utils;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.util.EntityUtils;
import org.bouncycastle.jce.interfaces.ECPublicKey;

/**
 * {@code nl.martijndwars:web-push}로 VAPID 서명과 AES128GCM 암호화를 수행하고,
 * 타임아웃이 설정된 {@link CloseableHttpClient}로 푸시 서버에 보낸다.
 */
@Slf4j
public class VapidWebPushClient implements WebPushClient {

    private final PushService pushService;
    private final CloseableHttpClient httpClient;
    private final int ttlSeconds;

    public VapidWebPushClient(PushService pushService, CloseableHttpClient httpClient, int ttlSeconds) {
        this.pushService = pushService;
        this.httpClient = httpClient;
        this.ttlSeconds = ttlSeconds;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public PushSendResult send(PushSubscription subscription, String payloadJson, PushUrgency urgency) {
        try {
            Notification notification = buildNotification(subscription, payloadJson, urgency);
            HttpPost post = pushService.preparePost(notification, Encoding.AES128GCM);
            try (CloseableHttpResponse response = httpClient.execute(post)) {
                int status = response.getStatusLine().getStatusCode();
                EntityUtils.consumeQuietly(response.getEntity());
                if (status >= 200 && status < 300) {
                    return PushSendResult.SUCCESS;
                }
                if (status == 404 || status == 410) {
                    return PushSendResult.GONE;
                }
                log.warn("Web Push 발송 실패 subscriptionId={} host={} status={}",
                        subscription.getId(), hostOf(subscription.getEndpoint()), status);
                return PushSendResult.FAILED;
            }
        } catch (Exception e) {
            log.warn("Web Push 발송 중 오류 subscriptionId={} host={} cause={}: {}",
                    subscription.getId(), hostOf(subscription.getEndpoint()),
                    e.getClass().getSimpleName(), e.getMessage());
            return PushSendResult.FAILED;
        }
    }

    Notification buildNotification(PushSubscription subscription, String payloadJson, PushUrgency urgency)
            throws Exception {
        ECPublicKey userPublicKey = (ECPublicKey) Utils.loadPublicKey(subscription.getP256dh());
        byte[] userAuth = decodeBase64Flexible(subscription.getAuth());
        byte[] payloadBytes = payloadJson.getBytes(StandardCharsets.UTF_8);
        return new Notification(
                subscription.getEndpoint(),
                userPublicKey,
                userAuth,
                payloadBytes,
                ttlSeconds,
                toLibraryUrgency(urgency),
                null);
    }

    static byte[] decodeBase64Flexible(String encoded) {
        String urlSafe = encoded.replace('+', '-').replace('/', '_').replace("=", "");
        return Base64.getUrlDecoder().decode(urlSafe);
    }

    private static Urgency toLibraryUrgency(PushUrgency urgency) {
        return urgency == PushUrgency.HIGH ? Urgency.HIGH : Urgency.NORMAL;
    }

    static String hostOf(String endpoint) {
        if (endpoint == null) {
            return "unknown";
        }
        try {
            String host = URI.create(endpoint).getHost();
            return host != null ? host : "unknown";
        } catch (IllegalArgumentException e) {
            return "invalid-uri";
        }
    }

    @PreDestroy
    public void close() {
        try {
            httpClient.close();
        } catch (IOException e) {
            log.debug("Web Push HTTP 클라이언트 종료 중 오류를 무시한다.", e);
        }
    }
}
