package com.knuawsteam2.backend.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Utils;
import org.apache.http.StatusLine;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.CloseableHttpClient;
import org.bouncycastle.jce.ECNamedCurveTable;
import org.bouncycastle.jce.interfaces.ECPrivateKey;
import org.bouncycastle.jce.interfaces.ECPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class VapidWebPushClientTest {

    static String vapidPublicKey;
    static String vapidPrivateKey;
    static String otherPublicKey;
    static String clientP256dh;
    static String clientAuth;

    @BeforeAll
    static void generateKeys() throws Exception {
        PushConfig.ensureBouncyCastleProvider();
        KeyPair serverKeyPair = generateEcKeyPair();
        vapidPublicKey = encodePublicKey(serverKeyPair);
        vapidPrivateKey = encodePrivateKey(serverKeyPair);

        KeyPair mismatchedKeyPair = generateEcKeyPair();
        otherPublicKey = encodePublicKey(mismatchedKeyPair);

        KeyPair clientKeyPair = generateEcKeyPair();
        clientP256dh = encodePublicKey(clientKeyPair);
        byte[] auth = new byte[16];
        new SecureRandom().nextBytes(auth);
        clientAuth = Base64.getUrlEncoder().withoutPadding().encodeToString(auth);
    }

    private static KeyPair generateEcKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("ECDH", BouncyCastleProvider.PROVIDER_NAME);
        generator.initialize(ECNamedCurveTable.getParameterSpec("prime256v1"));
        return generator.generateKeyPair();
    }

    private static String encodePublicKey(KeyPair keyPair) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Utils.encode((ECPublicKey) keyPair.getPublic()));
    }

    private static String encodePrivateKey(KeyPair keyPair) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Utils.encode((ECPrivateKey) keyPair.getPrivate()));
    }

    @Test
    void VAPID_키가_없으면_비활성_클라이언트를_만든다() throws Exception {
        PushProperties properties = new PushProperties(
                new PushProperties.Vapid(null, null, null), null, null, null);

        WebPushClient client = new PushConfig().webPushClient(properties);

        assertThat(client).isInstanceOf(NoOpWebPushClient.class);
        assertThat(client.isEnabled()).isFalse();
    }

    @Test
    void VAPID_키쌍이_맞으면_활성_클라이언트를_만든다() throws Exception {
        PushProperties properties = new PushProperties(
                new PushProperties.Vapid(vapidPublicKey, vapidPrivateKey, "mailto:test@example.com"),
                Duration.ofSeconds(5),
                Duration.ofSeconds(10),
                Duration.ofHours(1));

        WebPushClient client = new PushConfig().webPushClient(properties);
        try {
            assertThat(client).isInstanceOf(VapidWebPushClient.class);
            assertThat(client.isEnabled()).isTrue();
        } finally {
            ((VapidWebPushClient) client).close();
        }
    }

    @Test
    void VAPID_공개키와_비밀키가_서로_맞지_않으면_예외가_난다() {
        PushProperties properties = new PushProperties(
                new PushProperties.Vapid(otherPublicKey, vapidPrivateKey, "mailto:test@example.com"),
                Duration.ofSeconds(5),
                Duration.ofSeconds(10),
                Duration.ofHours(1));

        assertThatThrownBy(() -> new PushConfig().webPushClient(properties))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 암호화된_요청에_VAPID_서명과_Urgency_헤더를_실어_보내고_201이면_성공이다() throws Exception {
        CloseableHttpClient httpClient = mock(CloseableHttpClient.class);
        CloseableHttpResponse response = mockResponse(201);
        when(httpClient.execute(any(HttpPost.class))).thenReturn(response);

        PushService pushService = new PushService(vapidPublicKey, vapidPrivateKey, "mailto:test@example.com");
        VapidWebPushClient client = new VapidWebPushClient(pushService, httpClient, 3600);
        PushSubscription subscription = PushSubscription.forChild(
                null, "https://web.push.apple.com/device-1", clientP256dh, clientAuth);

        PushSendResult result = client.send(
                subscription, "{\"type\":\"alert-received\",\"alertId\":1}", PushUrgency.HIGH);

        assertThat(result).isEqualTo(PushSendResult.SUCCESS);
        ArgumentCaptor<HttpPost> postCaptor = ArgumentCaptor.forClass(HttpPost.class);
        verify(httpClient).execute(postCaptor.capture());
        HttpPost post = postCaptor.getValue();
        assertThat(post.getURI().toString()).isEqualTo("https://web.push.apple.com/device-1");
        assertThat(post.getFirstHeader("Content-Encoding").getValue()).isEqualTo("aes128gcm");
        assertThat(post.getFirstHeader("Urgency").getValue()).isEqualTo("high");
        assertThat(post.getFirstHeader("TTL").getValue()).isEqualTo("3600");
        assertThat(post.getFirstHeader("Authorization").getValue()).startsWith("vapid t=");
    }

    @Test
    void 상태코드_404와_410은_GONE으로_돌려준다() throws Exception {
        CloseableHttpClient httpClient = mock(CloseableHttpClient.class);
        CloseableHttpResponse response404 = mockResponse(404);
        CloseableHttpResponse response410 = mockResponse(410);
        when(httpClient.execute(any(HttpPost.class)))
                .thenReturn(response404, response410);

        PushService pushService = new PushService(vapidPublicKey, vapidPrivateKey, "mailto:test@example.com");
        VapidWebPushClient client = new VapidWebPushClient(pushService, httpClient, 3600);
        PushSubscription subscription = PushSubscription.forChild(
                null, "https://fcm.googleapis.com/wp/gone", clientP256dh, clientAuth);

        assertThat(client.send(subscription, "{}", PushUrgency.NORMAL)).isEqualTo(PushSendResult.GONE);
        assertThat(client.send(subscription, "{}", PushUrgency.NORMAL)).isEqualTo(PushSendResult.GONE);
    }

    @Test
    void 서버_오류나_네트워크_예외는_예외를_던지지_않고_FAILED를_돌려준다() throws Exception {
        CloseableHttpClient httpClient = mock(CloseableHttpClient.class);
        CloseableHttpResponse response503 = mockResponse(503);
        when(httpClient.execute(any(HttpPost.class)))
                .thenReturn(response503)
                .thenThrow(new IOException("timeout"));

        PushService pushService = new PushService(vapidPublicKey, vapidPrivateKey, "mailto:test@example.com");
        VapidWebPushClient client = new VapidWebPushClient(pushService, httpClient, 3600);
        PushSubscription subscription = PushSubscription.forChild(
                null, "https://fcm.googleapis.com/wp/err", clientP256dh, clientAuth);

        assertThat(client.send(subscription, "{}", PushUrgency.HIGH)).isEqualTo(PushSendResult.FAILED);
        assertThat(client.send(subscription, "{}", PushUrgency.HIGH)).isEqualTo(PushSendResult.FAILED);
    }

    private static CloseableHttpResponse mockResponse(int statusCode) {
        CloseableHttpResponse response = mock(CloseableHttpResponse.class);
        StatusLine statusLine = mock(StatusLine.class);
        when(statusLine.getStatusCode()).thenReturn(statusCode);
        when(response.getStatusLine()).thenReturn(statusLine);
        return response;
    }
}
