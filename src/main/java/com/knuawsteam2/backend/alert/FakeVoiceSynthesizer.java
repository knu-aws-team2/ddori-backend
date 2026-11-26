package com.knuawsteam2.backend.alert;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** 외부 호출 없는 가짜 합성기. 테스트와 로컬에서 쓴다. */
public class FakeVoiceSynthesizer implements VoiceSynthesizer {

    static final byte[] AUDIO = {'I', 'D', '3', 0, 1, 2, 3};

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
