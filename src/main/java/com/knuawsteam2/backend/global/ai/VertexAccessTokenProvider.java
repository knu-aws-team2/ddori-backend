package com.knuawsteam2.backend.global.ai;

/** Vertex AI 호출에 쓸 OAuth2 액세스 토큰을 준다. */
public interface VertexAccessTokenProvider {

    /** 유효한 액세스 토큰. 못 구하면 {@link VertexAiException}. */
    String accessToken();

    /** 다음 {@link #accessToken()}에서 강제로 새 토큰을 받게 한다. */
    void invalidate();
}
