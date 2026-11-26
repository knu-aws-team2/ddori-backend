package com.knuawsteam2.backend.alert;

/** 문장을 음성(MP3) 바이트로 바꾼다. */
public interface VoiceSynthesizer {

    byte[] synthesize(String text);

    /** 캐시 키 앞에 붙일 값. 목소리나 엔진이 바뀌면 달라져서 옛 음성을 다시 쓰지 않는다. */
    String cacheKeyPrefix();
}
