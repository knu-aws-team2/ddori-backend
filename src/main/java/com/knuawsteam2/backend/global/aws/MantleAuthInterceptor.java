package com.knuawsteam2.backend.global.aws;

import java.io.IOException;
import java.util.Objects;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/**
 * Bedrock Mantle 요청마다 {@code Authorization: Bearer ...} 헤더를 붙이는 인터셉터.
 */
public class MantleAuthInterceptor implements ClientHttpRequestInterceptor {

    private final MantleTokenProvider tokenProvider;

    MantleAuthInterceptor(MantleTokenProvider tokenProvider) {
        this.tokenProvider = Objects.requireNonNull(tokenProvider, "tokenProvider");
    }

    @Override
    public ClientHttpResponse intercept(
            HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
        String token = tokenProvider.getToken();
        request.getHeaders().setBearerAuth(token);
        return execution.execute(request, body);
    }
}
