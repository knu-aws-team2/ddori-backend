package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FakeVoiceSynthesizerTest {

    @Test
    void 가짜_음성은_재생할_수_있는_MP3_프레임으로_이루어진다() {
        byte[] audio = new FakeVoiceSynthesizer().synthesize("지진이 났어요.");

        assertThat(audio.length % FakeVoiceSynthesizer.FRAME_SIZE).isZero();
        for (int offset = 0; offset < audio.length; offset += FakeVoiceSynthesizer.FRAME_SIZE) {
            // 프레임 동기 11비트(0xFFE), MPEG1 Layer3, 128kbps, 44.1kHz, 패딩 없음
            assertThat(audio[offset] & 0xFF).isEqualTo(0xFF);
            assertThat(audio[offset + 1] & 0xFE).isEqualTo(0xFA);
            assertThat(audio[offset + 2] & 0xFF).isEqualTo(0x90);
        }
    }
}
