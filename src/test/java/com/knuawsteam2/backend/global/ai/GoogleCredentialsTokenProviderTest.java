package com.knuawsteam2.backend.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.auth.oauth2.ServiceAccountCredentials;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class GoogleCredentialsTokenProviderTest {

    private static String b64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String serviceAccountBase64() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        byte[] der = generator.generateKeyPair().getPrivate().getEncoded();
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8)).encodeToString(der)
                + "\n-----END PRIVATE KEY-----\n";
        String json = "{\"type\":\"service_account\",\"project_id\":\"p\",\"private_key_id\":\"kid\","
                + "\"private_key\":\"" + pem.replace("\n", "\\n") + "\","
                + "\"client_email\":\"sa@p.iam.gserviceaccount.com\",\"client_id\":\"123\","
                + "\"token_uri\":\"https://oauth2.googleapis.com/token\"}";
        return b64(json);
    }

    @Test
    void 서비스_계정_키로_만들면_cloud_platform_범위가_붙는다() throws Exception {
        GoogleCredentialsTokenProvider provider = new GoogleCredentialsTokenProvider(" " + serviceAccountBase64() + "\n");

        assertThat(((ServiceAccountCredentials) provider.credentials()).getScopes()).contains("https://www.googleapis.com/auth/cloud-platform");
    }

    @Test
    void 줄바꿈이_섞인_Base64도_읽는다() throws Exception {
        String plain = serviceAccountBase64();
        StringBuilder wrapped = new StringBuilder();
        for (int i = 0; i < plain.length(); i += 60) {
            wrapped.append(plain, i, Math.min(plain.length(), i + 60)).append("\n");
        }

        GoogleCredentialsTokenProvider provider = new GoogleCredentialsTokenProvider(wrapped.toString());

        assertThat(provider.credentials()).isNotNull();
    }

    @Test
    void 깨진_값은_IllegalStateException이고_메시지에_입력값이_없다() {
        for (String bad : new String[] {"not-base64!!", b64("{}"), b64("hello")}) {
            assertThatThrownBy(() -> new GoogleCredentialsTokenProvider(bad))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageNotContaining(bad)
                    .hasMessageNotContaining("hello");
        }
    }

    @Test
    void 빈_값이면_만들어지고_토큰을_달라고_하면_VertexAiException() {
        for (String empty : new String[] {null, "", "   "}) {
            GoogleCredentialsTokenProvider provider = new GoogleCredentialsTokenProvider(empty);

            assertThatThrownBy(provider::accessToken)
                    .isInstanceOf(VertexAiException.class)
                    .hasMessageContaining("AI_VERTEX_CREDENTIALS_BASE64");
        }
    }
}
