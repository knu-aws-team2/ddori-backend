package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.Instant;
import com.knuawsteam2.backend.global.aws.AwsBedrockProperties;
import com.knuawsteam2.backend.global.aws.BedrockGuardrailClient;
import com.knuawsteam2.backend.global.aws.GuardrailCheckException;
import com.knuawsteam2.backend.global.aws.GuardrailRef;
import com.knuawsteam2.backend.global.aws.GuardrailResult;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

@ExtendWith(MockitoExtension.class)
class EasyMessageConversionListenerTest {

    @Mock
    EasyMessageConverter converter;

    @Mock
    EasyMessageValidator validator;

    @Mock
    DisasterAlertService service;

    @Mock
    ObjectProvider<BedrockGuardrailClient> guardrailProvider;

    @Mock
    ObjectProvider<AwsBedrockProperties> propertiesProvider;

    @Mock
    BedrockGuardrailClient guardrail;

    static final GuardrailRef EASY_REF = new GuardrailRef("easy", "1");
    static final AwsBedrockProperties EASY_PROPS = props(EASY_REF, GuardrailRef.none());

    static AwsBedrockProperties props(GuardrailRef easy, GuardrailRef qa) {
        return new AwsBedrockProperties(true, "kb", new AwsBedrockProperties.Guardrails(easy, qa), null, null);
    }

    EasyMessageConversionListener listener;

    DisasterMessage message = new DisasterMessage(
            "MOCK-1", "지진 발생. 낙하물 주의.", "대구광역시 북구", "긴급재난", "지진", Instant.now());
    DisasterAlertCreatedEvent event = new DisasterAlertCreatedEvent(1L, message);
    EasyMessage easy = new EasyMessage("땅이 흔들려요.", List.of(new Term("낙하물", "떨어지는 물건")));

    Logger logger = (Logger) LoggerFactory.getLogger(EasyMessageConversionListener.class);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void setUp() {
        listener = new EasyMessageConversionListener(converter, validator, service, guardrailProvider, propertiesProvider);
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detach() {
        logger.detachAppender(appender);
    }

    private List<String> infoLogs() {
        return appender.list.stream()
                .filter(e -> e.getLevel() == Level.INFO)
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
    }

    @Test
    void 성공하면_알림_번호와_변환기_이름과_Guardrail_검사_여부를_로그로_남긴다() {
        given(guardrailProvider.getIfAvailable()).willReturn(guardrail);
        given(propertiesProvider.getIfAvailable()).willReturn(EASY_PROPS);
        given(guardrail.checkGrounded(EASY_REF, message.message(), QUERY, easy.sentence()))
                .willReturn(new GuardrailResult(false, List.of()));
        given(converter.convert(message)).willReturn(easy);
        given(converter.name()).willReturn("vertex/gemini-3.5-flash-lite");

        listener.onAlertCreated(event);

        assertThat(infoLogs()).singleElement().asString()
                .contains("alertId=1", "converter=vertex/gemini-3.5-flash-lite", "guardrail=true", "elapsedMs=")
                .doesNotContain(easy.sentence());
    }

    @Test
    void Guardrail이_꺼져_있으면_성공_로그에_검사하지_않았다고_남긴다() {
        given(guardrailProvider.getIfAvailable()).willReturn(null);
        given(converter.convert(message)).willReturn(easy);
        given(converter.name()).willReturn("fake");

        listener.onAlertCreated(event);

        assertThat(infoLogs()).singleElement().asString().contains("guardrail=false");
    }

    @Test
    void 쉬운_말_Guardrail이_비고_Q_A만_있으면_검사하지_않고_진행한다() {
        given(guardrailProvider.getIfAvailable()).willReturn(guardrail);
        given(propertiesProvider.getIfAvailable())
                .willReturn(props(GuardrailRef.none(), new GuardrailRef("qa", "3")));
        given(converter.convert(message)).willReturn(easy);
        given(converter.name()).willReturn("fake");

        listener.onAlertCreated(event);

        verify(guardrail, never()).checkGrounded(any(), any(), any(), any());
        verify(service).completeConversion(1L, easy, "fake");
        assertThat(infoLogs()).singleElement().asString().contains("guardrail=false");
    }

    @Test
    void 실패하면_성공_로그를_남기지_않는다() {
        given(converter.convert(message)).willThrow(new EasyMessageConversionException("boom"));

        listener.onAlertCreated(event);

        assertThat(infoLogs()).isEmpty();
    }

    @Test
    void 변환과_검사에_성공하면_결과를_저장한다() {
        given(guardrailProvider.getIfAvailable()).willReturn(null);
        given(converter.convert(message)).willReturn(easy);
        given(converter.name()).willReturn("fake");

        listener.onAlertCreated(event);

        verify(validator).validate(message.message(), easy);
        verify(service).completeConversion(1L, easy, "fake");
        verify(service, never()).failConversion(any());
    }

    @Test
    void 저장할_때는_공백을_정리한_값을_넘긴다() {
        given(guardrailProvider.getIfAvailable()).willReturn(null);
        EasyMessage raw = new EasyMessage("  땅이\n흔들려요.  ", List.of(new Term(" 낙하물 ", " 떨어지는  물건 ")));
        given(converter.convert(message)).willReturn(raw);
        given(converter.name()).willReturn("fake");

        listener.onAlertCreated(event);

        verify(service).completeConversion(1L,
                new EasyMessage("땅이 흔들려요.", List.of(new Term("낙하물", "떨어지는 물건"))), "fake");
    }

    static final String QUERY = "이 재난문자를 초등학교 저학년이 이해할 수 있는 쉬운 말로 바꿔 줘.";

    @Test
    void Guardrail을_통과하면_원문과_변환_문장으로_검사하고_저장한다() {
        given(converter.convert(message)).willReturn(easy);
        given(converter.name()).willReturn("fake");
        given(guardrailProvider.getIfAvailable()).willReturn(guardrail);
        given(propertiesProvider.getIfAvailable()).willReturn(EASY_PROPS);
        given(guardrail.checkGrounded(EASY_REF, message.message(), QUERY, easy.sentence()))
                .willReturn(new GuardrailResult(false, List.of()));

        listener.onAlertCreated(event);

        verify(service).completeConversion(1L, easy, "fake");
        verify(service, never()).failConversion(any());
    }

    @Test
    void Guardrail이_막으면_실패로_기록한다() {
        given(converter.convert(message)).willReturn(easy);
        given(guardrailProvider.getIfAvailable()).willReturn(guardrail);
        given(propertiesProvider.getIfAvailable()).willReturn(EASY_PROPS);
        given(guardrail.checkGrounded(EASY_REF, message.message(), QUERY, easy.sentence()))
                .willReturn(new GuardrailResult(true, List.of("GROUNDING")));

        listener.onAlertCreated(event);

        verify(service).failConversion(1L);
        verify(service, never()).completeConversion(any(), any(), any());
    }

    @Test
    void Guardrail_검사를_못_하면_실패로_기록한다() {
        given(converter.convert(message)).willReturn(easy);
        given(guardrailProvider.getIfAvailable()).willReturn(guardrail);
        given(propertiesProvider.getIfAvailable()).willReturn(EASY_PROPS);
        given(guardrail.checkGrounded(any(), any(), any(), any())).willThrow(new GuardrailCheckException("검사 실패", null));

        listener.onAlertCreated(event);

        verify(service).failConversion(1L);
        verify(service, never()).completeConversion(any(), any(), any());
    }

    @Test
    void 출력_검사에서_이미_실패하면_Guardrail을_부르지_않는다() {
        given(converter.convert(message)).willReturn(easy);
        willThrow(new EasyMessageConversionException("검사 실패")).given(validator).validate(message.message(), easy);

        listener.onAlertCreated(event);

        verify(guardrailProvider, never()).getIfAvailable();
        verify(guardrail, never()).checkGrounded(any(), any(), any(), any());
        verify(service).failConversion(1L);
    }

    @Test
    void 변환_예외가_나면_실패로_기록한다() {
        given(converter.convert(message)).willThrow(new EasyMessageConversionException("실패"));

        listener.onAlertCreated(event);

        verify(service).failConversion(1L);
        verify(service, never()).completeConversion(any(), any(), any());
    }

    @Test
    void 출력_검사에_실패하면_실패로_기록한다() {
        given(converter.convert(message)).willReturn(easy);
        willThrow(new EasyMessageConversionException("검사 실패")).given(validator).validate(message.message(), easy);

        listener.onAlertCreated(event);

        verify(service).failConversion(1L);
        verify(service, never()).completeConversion(any(), any(), any());
    }

    @Test
    void 예상하지_못한_예외도_실패로_기록하고_밖으로_던지지_않는다() {
        given(converter.convert(message)).willThrow(new IllegalStateException("boom"));

        assertThatCode(() -> listener.onAlertCreated(event)).doesNotThrowAnyException();

        verify(service).failConversion(1L);
    }

    @Test
    void 실패_기록마저_예외가_나도_밖으로_던지지_않는다() {
        given(converter.convert(message)).willThrow(new IllegalStateException("boom"));
        willThrow(new IllegalStateException("db down")).given(service).failConversion(1L);

        assertThatCode(() -> listener.onAlertCreated(event)).doesNotThrowAnyException();
    }
}
