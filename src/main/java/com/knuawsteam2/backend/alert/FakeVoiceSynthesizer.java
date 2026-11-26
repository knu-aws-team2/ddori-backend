package com.knuawsteam2.backend.alert;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** 외부 호출 없는 가짜 합성기. 테스트와 로컬에서 쓴다. */
public class FakeVoiceSynthesizer implements VoiceSynthesizer {

    /** MPEG1 Layer3 128kbps 44.1kHz 모노 무음 프레임 8개(약 0.2초). 브라우저가 실제로 재생할 수 있다. */
    static final int FRAME_SIZE = 417;

    static final byte[] AUDIO = silentMp3(8);

    private static byte[] silentMp3(int frames) {
        byte[] audio = new byte[FRAME_SIZE * frames];
        for (int i = 0; i < frames; i++) {
            int offset = i * FRAME_SIZE;
            audio[offset] = (byte) 0xFF;
            audio[offset + 1] = (byte) 0xFB;
            audio[offset + 2] = (byte) 0x90;
            audio[offset + 3] = (byte) 0xC4;
        }
        return audio;
    }

    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<String> lastText = new AtomicReference<>();
    private final AtomicBoolean failNext = new AtomicBoolean();

    @Override
    public byte[] synthesize(String text) {
        calls.incrementAndGet();
        lastText.set(text);
        if (failNext.compareAndSet(true, false)) {
            throw new VoiceSynthesisFailedException(new IllegalStateException("fake failure"));
        }
        return AUDIO.clone();
    }

    @Override
    public String cacheKeyPrefix() {
        return "fake";
    }

    public int calls() {
        return calls.get();
    }

    public String lastText() {
        return lastText.get();
    }

    public void failNext() {
        failNext.set(true);
    }

    public void reset() {
        calls.set(0);
        lastText.set(null);
        failNext.set(false);
    }
}
