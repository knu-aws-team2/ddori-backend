package com.knuawsteam2.backend.push;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Web Push(VAPID) 설정.
 * VAPID 공개키·비밀키·subject가 모두 비어 있으면 푸시 발송을 끄고 앱은 그대로 뜬다.
 * 일부만 채워져 있거나 형식이 틀리면 설정 실수를 바로 알 수 있게 시작 시 예외를 낸다.
 */
@ConfigurationProperties("push")
public record PushProperties(
        Vapid vapid,
        Duration connectTimeout,
        Duration readTimeout,
        Duration ttl) {

    public PushProperties {
        if (vapid == null) {
            vapid = new Vapid(null, null, null);
        }
        if (connectTimeout == null) {
            connectTimeout = Duration.ofSeconds(5);
        }
        if (readTimeout == null) {
            readTimeout = Duration.ofSeconds(10);
        }
        if (ttl == null) {
            ttl = Duration.ofHours(1);
        }
        if (connectTimeout.isZero() || connectTimeout.isNegative()) {
            throw new IllegalArgumentException("push.connect-timeout은 0보다 커야 합니다.");
        }
        if (readTimeout.isZero() || readTimeout.isNegative()) {
            throw new IllegalArgumentException("push.read-timeout은 0보다 커야 합니다.");
        }
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("push.ttl은 0보다 커야 합니다.");
        }
    }

    public boolean enabled() {
        return vapid.enabled();
    }

    public record Vapid(String publicKey, String privateKey, String subject) {

        public Vapid {
            publicKey = blankToNull(publicKey);
            privateKey = blankToNull(privateKey);
            subject = blankToNull(subject);
            boolean allBlank = publicKey == null && privateKey == null && subject == null;
            boolean allPresent = publicKey != null && privateKey != null && subject != null;
            if (!allBlank && !allPresent) {
                throw new IllegalStateException(
                        "Web Push 설정은 VAPID_PUBLIC_KEY, VAPID_PRIVATE_KEY, VAPID_SUBJECT를 모두 넣거나 모두 비워야 합니다.");
            }
            if (allPresent && !subject.startsWith("mailto:") && !subject.startsWith("https://")) {
                throw new IllegalStateException(
                        "VAPID_SUBJECT는 mailto: 또는 https:// 로 시작해야 합니다.");
            }
        }

        public boolean enabled() {
            return publicKey != null;
        }

        private static String blankToNull(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            return value.trim();
        }

        @Override
        public String toString() {
            return "Vapid[publicKey=" + publicKey + ", privateKey=[PROTECTED], subject=" + subject + "]";
        }
    }
}
