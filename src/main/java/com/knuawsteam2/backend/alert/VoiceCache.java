package com.knuawsteam2.backend.alert;

import java.util.LinkedHashMap;
import java.util.Map;

/** 합성한 음성을 메모리에 최근에 쓴 순서로 기억한다. 가득 차면 가장 오래 안 쓴 것부터 버린다. */
public class VoiceCache {

    private final Map<String, byte[]> entries;

    public VoiceCache(int maxSize) {
        this.entries = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
                return size() > maxSize;
            }
        };
    }

    public synchronized byte[] get(String key) {
        return entries.get(key);
    }

    public synchronized void put(String key, byte[] audio) {
        entries.put(key, audio);
    }

    public synchronized int size() {
        return entries.size();
    }
}
