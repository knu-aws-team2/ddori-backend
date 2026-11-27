package com.knuawsteam2.backend.alert;

import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 재난 알림 음성(Polly) 설정. 기본은 {@code none}이라 음성 API는 503을 돌려준다.
 * 시간 제한은 AWS SDK 옵션 이름 그대로다. {@code attemptTimeout}은 요청 한 번, {@code totalTimeout}은 재시도까지 전체다.
 */
@ConfigurationProperties("alert.voice")
public record AlertVoiceProperties(
        String provider,
        String voiceId,
        String engine,
        Duration attemptTimeout,
        Duration totalTimeout,
        int cacheSize) {

    private static final Set<String> PROVIDERS = Set.of("none", "fake", "polly");
    private static final Set<String> ENGINES = Set.of("standard", "neural", "generative");

    public AlertVoiceProperties {
        provider = provider == null || provider.isBlank() ? "none" : provider.trim().toLowerCase(Locale.ROOT);
        voiceId = voiceId == null || voiceId.isBlank() ? "Seoyeon" : voiceId.trim();
        engine = engine == null || engine.isBlank() ? "generative" : engine.trim().toLowerCase(Locale.ROOT);
        if (attemptTimeout == null) {
            attemptTimeout = Duration.ofSeconds(5);
        }
        if (totalTimeout == null) {
            totalTimeout = Duration.ofSeconds(10);
        }
        if (cacheSize == 0) {
            cacheSize = 200;
        }
        if (!PROVIDERS.contains(provider)) {
            throw new IllegalArgumentException("alert.voice.provider는 none, fake, polly 중 하나여야 한다.");
        }
        if (!ENGINES.contains(engine)) {
            throw new IllegalArgumentException("alert.voice.engine은 standard, neural, generative 중 하나여야 한다.");
        }
        if (attemptTimeout.isZero() || attemptTimeout.isNegative()) {
            throw new IllegalArgumentException("alert.voice.attempt-timeout은 0보다 커야 한다.");
        }
        if (totalTimeout.isZero() || totalTimeout.isNegative()) {
            throw new IllegalArgumentException("alert.voice.total-timeout은 0보다 커야 한다.");
        }
        if (totalTimeout.compareTo(attemptTimeout) < 0) {
            throw new IllegalArgumentException("alert.voice.total-timeout은 attempt-timeout 이상이어야 한다.");
        }
        if (cacheSize < 1) {
            throw new IllegalArgumentException("alert.voice.cache-size는 1 이상이어야 한다.");
        }
    }
}
