package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EasyMessageConversionListenerTest {

    @Mock
    EasyMessageConverter converter;

    @Mock
    EasyMessageValidator validator;

    @Mock
    DisasterAlertService service;

    EasyMessageConversionListener listener;

    DisasterMessage message = new DisasterMessage(
            "MOCK-1", "지진 발생. 낙하물 주의.", "대구광역시 북구", "긴급재난", "지진", Instant.now());
    DisasterAlertCreatedEvent event = new DisasterAlertCreatedEvent(1L, message);
    EasyMessage easy = new EasyMessage("땅이 흔들려요.", List.of(new Term("낙하물", "떨어지는 물건")));

    @BeforeEach
    void setUp() {
        listener = new EasyMessageConversionListener(converter, validator, service);
    }

    @Test
    void 변환과_검사에_성공하면_결과를_저장한다() {
        given(converter.convert(message)).willReturn(easy);
        given(converter.name()).willReturn("fake");

        listener.onAlertCreated(event);

        verify(validator).validate(message.message(), easy);
        verify(service).completeConversion(1L, easy, "fake");
        verify(service, never()).failConversion(any());
    }

    @Test
    void 저장할_때는_공백을_정리한_값을_넘긴다() {
        EasyMessage raw = new EasyMessage("  땅이\n흔들려요.  ", List.of(new Term(" 낙하물 ", " 떨어지는  물건 ")));
        given(converter.convert(message)).willReturn(raw);
        given(converter.name()).willReturn("fake");

        listener.onAlertCreated(event);

        verify(service).completeConversion(1L,
                new EasyMessage("땅이 흔들려요.", List.of(new Term("낙하물", "떨어지는 물건"))), "fake");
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
