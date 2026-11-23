package com.knuawsteam2.backend.account;

/**
 * @param accessToken API를 부를 때 Authorization: Bearer 헤더에 넣는 토큰
 * @param expiresIn   토큰이 만료되기까지 남은 시간(초)
 */
public record LoginResponse(String accessToken, long expiresIn) {
}
