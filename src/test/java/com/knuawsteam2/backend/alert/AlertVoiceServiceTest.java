package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

class AlertVoiceServiceTest {

    ChildAlertService childAlertService = mock(ChildAlertService.class);
    FakeVoiceSynthesizer synthesizer = new FakeVoiceSynthesizer();
    AlertVoiceService service;

    @BeforeEach
    void setUp() {
        service = new AlertVoiceService(
                childAlertService, providerOf(synthesizer),
                new AlertVoiceProperties("fake", null, null, null, null, 10));
    }

    static ObjectProvider<VoiceSynthesizer> providerOf(VoiceSynthesizer synthesizer) {
        StaticListableBeanFactory factory = new StaticListableBeanFactory();
        if (synthesizer != null) {
            factory.addBean("voiceSynthesizer", synthesizer);
        }
        return factory.getBeanProvider(VoiceSynthesizer.class);
    }

    @Test
    void 합성기가_없으면_알림을_찾기_전에_음성_사용_불가로_거절한다() {
        AlertVoiceService noVoice = new AlertVoiceService(
                childAlertService, providerOf(null), new AlertVoiceProperties("none", null, null, null, null, 10));

        assertThatThrownBy(() -> noVoice.getVoice(1L, 2L)).isInstanceOf(VoiceUnavailableException.class);
        verifyNoInteractions(childAlertService);
    }

    @Test
    void 같은_문장을_두_번_요청하면_한_번만_합성한다() {
        when(childAlertService.getSpokenText(1L, 2L)).thenReturn("지진이 났어요.");

        byte[] first = service.getVoice(1L, 2L);
        byte[] second = service.getVoice(1L, 2L);

        assertThat(synthesizer.calls()).isEqualTo(1);
        assertThat(first).isEqualTo(FakeVoiceSynthesizer.AUDIO).isEqualTo(second);
    }

    @Test
    void 문장이_바뀌면_새로_합성한다() {
        when(childAlertService.getSpokenText(1L, 2L)).thenReturn("기본 문장이에요.", "쉬운 말이에요.");

        service.getVoice(1L, 2L);
        service.getVoice(1L, 2L);

        assertThat(synthesizer.calls()).isEqualTo(2);
        assertThat(synthesizer.lastText()).isEqualTo("쉬운 말이에요.");
    }

    @Test
    void 합성에_실패해도_다음_요청은_다시_합성해_성공한다() {
        when(childAlertService.getSpokenText(1L, 2L)).thenReturn("지진이 났어요.");
        synthesizer.failNext();

        assertThatThrownBy(() -> service.getVoice(1L, 2L)).isInstanceOf(VoiceSynthesisFailedException.class);
        byte[] retry = service.getVoice(1L, 2L);

        assertThat(retry).isEqualTo(FakeVoiceSynthesizer.AUDIO);
        assertThat(synthesizer.calls()).isEqualTo(2);
    }

    @Test
    void 알림을_못_찾으면_그대로_던지고_합성하지_않는다() {
        when(childAlertService.getSpokenText(1L, 2L)).thenThrow(new AlertNotFoundException());

        assertThatThrownBy(() -> service.getVoice(1L, 2L)).isInstanceOf(AlertNotFoundException.class);
        assertThat(synthesizer.calls()).isZero();
    }
}
