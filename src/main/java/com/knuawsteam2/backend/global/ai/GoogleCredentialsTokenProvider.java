package com.knuawsteam2.backend.global.ai;

import com.google.auth.oauth2.GoogleCredentials;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Base64로 넣은 서비스 계정 키로 Vertex AI용 액세스 토큰을 받는다. */
public class GoogleCredentialsTokenProvider implements VertexAccessTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(GoogleCredentialsTokenProvider.class);
    private static final String SCOPE = "https://www.googleapis.com/auth/cloud-platform";

    private final GoogleCredentials credentials;
    private boolean invalidated;

    public GoogleCredentialsTokenProvider(String credentialsBase64) {
        if (credentialsBase64 == null || credentialsBase64.isBlank()) {
            this.credentials = null;
            log.warn("Vertex AI 자격 증명(AI_VERTEX_CREDENTIALS_BASE64)이 비어 있어 호출은 모두 실패로 처리된다.");
        } else {
            this.credentials = load(credentialsBase64.trim());
        }
    }

    private static GoogleCredentials load(String base64) {
        try {
            byte[] json = Base64.getDecoder().decode(base64.replaceAll("\\s", ""));
            return GoogleCredentials.fromStream(new ByteArrayInputStream(json)).createScoped(List.of(SCOPE));
        } catch (IOException | RuntimeException e) {
            // 키 내용이 메시지에 섞이지 않도록 원인은 cause로만 넣는다.
            throw new IllegalStateException("AI_VERTEX_CREDENTIALS_BASE64를 서비스 계정 키로 읽지 못했다.", e);
        }
    }

    @Override
    public synchronized String accessToken() {
        if (credentials == null) {
            throw new VertexAiException("Vertex AI 자격 증명(AI_VERTEX_CREDENTIALS_BASE64)이 설정되지 않았다.");
        }
        try {
            if (invalidated) {
                credentials.refresh();
                invalidated = false;
            } else {
                credentials.refreshIfExpired();
            }
            return credentials.getAccessToken().getTokenValue();
        } catch (IOException e) {
            throw new VertexAiException("Vertex AI 액세스 토큰을 받지 못했다.", e);
        }
    }

    @Override
    public synchronized void invalidate() {
        invalidated = true;
    }

    GoogleCredentials credentials() {
        return credentials;
    }
}
