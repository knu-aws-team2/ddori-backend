package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.global.exception.ErrorCode;
import com.knuawsteam2.backend.global.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.polly.PollyClient;
import software.amazon.awssdk.services.polly.model.Engine;
import software.amazon.awssdk.services.polly.model.OutputFormat;
import software.amazon.awssdk.services.polly.model.SynthesizeSpeechRequest;
import software.amazon.awssdk.services.polly.model.SynthesizeSpeechResponse;
import software.amazon.awssdk.services.polly.model.TextType;

class PollyVoiceSynthesizerTest {

    private final PollyClient pollyClient = mock(PollyClient.class);
    private final PollyVoiceSynthesizer synthesizer = new PollyVoiceSynthesizer(pollyClient, "Seoyeon", "neural");

    @Test
    void 문장을_정해진_목소리와_엔진으로_합성하고_응답_바이트를_그대로_돌려준다() {
        byte[] audio = {1, 2, 3, 4};
        when(pollyClient.synthesizeSpeechAsBytes(any(SynthesizeSpeechRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(SynthesizeSpeechResponse.builder().build(), audio));

        byte[] result = synthesizer.synthesize("지진이 났어요.");

        assertThat(result).isEqualTo(audio);
        ArgumentCaptor<SynthesizeSpeechRequest> captor = ArgumentCaptor.forClass(SynthesizeSpeechRequest.class);
        verify(pollyClient).synthesizeSpeechAsBytes(captor.capture());
        SynthesizeSpeechRequest request = captor.getValue();
        assertThat(request.voiceId().toString()).isEqualTo("Seoyeon");
        assertThat(request.engine()).isEqualTo(Engine.NEURAL);
        assertThat(request.outputFormat()).isEqualTo(OutputFormat.MP3);
        assertThat(request.textType()).isEqualTo(TextType.TEXT);
        assertThat(request.text()).isEqualTo("지진이 났어요.");
    }

    @Test
    void Polly가_실패하면_VoiceSynthesisFailedException으로_바꾼다() {
        when(pollyClient.synthesizeSpeechAsBytes(any(SynthesizeSpeechRequest.class)))
                .thenThrow(SdkException.create("boom", null));

        assertThatThrownBy(() -> synthesizer.synthesize("지진이 났어요."))
                .isInstanceOf(VoiceSynthesisFailedException.class)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.VOICE_SYNTHESIS_FAILED);
    }

    @Test
    void 캐시_키_접두사에_목소리와_엔진이_들어간다() {
        assertThat(synthesizer.cacheKeyPrefix()).isEqualTo("polly:Seoyeon:neural");
    }

    @Test
    void 기본_엔진인_generative로_합성을_요청하고_캐시_키에도_넣는다() {
        PollyVoiceSynthesizer generative = new PollyVoiceSynthesizer(pollyClient, "Seoyeon", "generative");
        when(pollyClient.synthesizeSpeechAsBytes(any(SynthesizeSpeechRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(SynthesizeSpeechResponse.builder().build(), new byte[] {1}));

        generative.synthesize("지진이 났어요.");

        ArgumentCaptor<SynthesizeSpeechRequest> captor = ArgumentCaptor.forClass(SynthesizeSpeechRequest.class);
        verify(pollyClient).synthesizeSpeechAsBytes(captor.capture());
        assertThat(captor.getValue().engine()).isEqualTo(Engine.GENERATIVE);
        assertThat(captor.getValue().outputFormat()).isEqualTo(OutputFormat.MP3);
        assertThat(generative.cacheKeyPrefix()).isEqualTo("polly:Seoyeon:generative");
    }
}
