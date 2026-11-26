package com.knuawsteam2.backend.alert;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 알림 안내 문장을 음성으로 만든다. 트랜잭션을 걸지 않는다.
 * 문장 판정은 ChildAlertService 의 읽기 트랜잭션 안에서 끝나고, 외부 합성 호출은 그 밖에서 한다.
 * 캐시 키에 문장 해시를 넣어서 같은 알림의 문장이 기본 문장에서 쉬운 말로 바뀌면 새로 합성한다.
 */
@Service
public class AlertVoiceService {

    private final ChildAlertService childAlertService;
    private final ObjectProvider<VoiceSynthesizer> synthesizerProvider;
    private final VoiceCache cache;

    public AlertVoiceService(
            ChildAlertService childAlertService,
            ObjectProvider<VoiceSynthesizer> synthesizerProvider,
            AlertVoiceProperties properties) {
        this.childAlertService = childAlertService;
        this.synthesizerProvider = synthesizerProvider;
        this.cache = new VoiceCache(properties.cacheSize());
    }

    public byte[] getVoice(Long childId, Long alertId) {
        childAlertService.requireChild(childId);
        VoiceSynthesizer synthesizer = synthesizerProvider.getIfAvailable();
        if (synthesizer == null) {
            throw new VoiceUnavailableException();
        }
        String text = childAlertService.getSpokenText(childId, alertId);
        String key = synthesizer.cacheKeyPrefix() + ":" + sha256Hex(text);
        byte[] cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        byte[] audio = synthesizer.synthesize(text);
        cache.put(key, audio);
        return audio;
    }

    private static String sha256Hex(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
