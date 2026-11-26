package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VoiceCacheTest {

    @Test
    void 가득_차면_가장_오래_안_쓴_항목이_사라진다() {
        VoiceCache cache = new VoiceCache(2);
        cache.put("a", new byte[] {1});
        cache.put("b", new byte[] {2});
        cache.put("c", new byte[] {3});

        assertThat(cache.get("a")).isNull();
        assertThat(cache.get("b")).containsExactly(2);
        assertThat(cache.get("c")).containsExactly(3);
        assertThat(cache.size()).isEqualTo(2);
    }

    @Test
    void 읽은_항목은_최근에_쓴_것으로_친다() {
        VoiceCache cache = new VoiceCache(2);
        cache.put("a", new byte[] {1});
        cache.put("b", new byte[] {2});
        cache.get("a");
        cache.put("c", new byte[] {3});

        assertThat(cache.get("b")).isNull();
        assertThat(cache.get("a")).containsExactly(1);
    }
}
