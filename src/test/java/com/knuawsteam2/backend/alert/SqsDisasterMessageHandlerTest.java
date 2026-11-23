package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.Instant;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class SqsDisasterMessageHandlerTest {

    private static final ValidatorFactory VALIDATOR_FACTORY =
            Validation.buildDefaultValidatorFactory();

    // lambda/collector.py가 보내는 형식 그대로다.
    private static final String BODY = """
            {
              "serialNumber": "218001",
              "message": "[행정안전부] 대구 북구 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
              "regionName": "대구광역시 북구",
              "emergencyStep": "긴급재난",
              "disasterType": "지진",
              "issuedAt": "2026-11-20T10:15:00+09:00"
            }
            """;

    @Mock
    DisasterAlertService service;

    SqsDisasterMessageHandler handler;

    @BeforeEach
    void setUp() {
        Validator validator = VALIDATOR_FACTORY.getValidator();
        handler = new SqsDisasterMessageHandler(JsonMapper.builder().build(), validator, service);
    }

    @AfterAll
    static void closeValidatorFactory() {
        VALIDATOR_FACTORY.close();
    }

    @Test
    void 메시지를_DisasterMessage로_바꾼다() {
        DisasterMessage message = handler.toDisasterMessage("m-1", BODY).orElseThrow();

        assertThat(message).isEqualTo(new DisasterMessage(
                "218001",
                "[행정안전부] 대구 북구 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
                "대구광역시 북구",
                "긴급재난",
                "지진",
                Instant.parse("2026-11-20T01:15:00Z")));
    }

    @Test
    void 모의_API와_같은_서비스_메서드로_넘긴다() {
        given(service.receive(any())).willReturn(new DisasterAlertService.ReceiveResult(alert(), true));

        boolean handled = handler.handle("m-1", BODY);

        assertThat(handled).isTrue();
        verify(service).receive(handler.toDisasterMessage("m-1", BODY).orElseThrow());
    }

    @Test
    void 이미_받은_문자도_처리한_것으로_본다() {
        given(service.receive(any())).willReturn(new DisasterAlertService.ReceiveResult(alert(), false));

        assertThat(handler.handle("m-1", BODY)).isTrue();
    }

    @Test
    void 모르는_필드가_있어도_받는다() {
        String body = BODY.replace("\"serialNumber\"", "\"extra\": 1, \"serialNumber\"");

        assertThat(handler.toDisasterMessage("m-1", body)).isPresent();
    }

    @Test
    void JSON_형식이_틀리면_서비스를_부르지_않는다() {
        for (String body : new String[] {"{not json", "", "null", "[]"}) {
            assertThat(handler.handle("m-1", body)).as(body).isFalse();
        }

        verify(service, never()).receive(any());
    }

    @Test
    void 필수값이_없으면_서비스를_부르지_않는다() {
        String[] fields = {"serialNumber", "message", "regionName", "emergencyStep", "disasterType", "issuedAt"};
        for (String field : fields) {
            String body = BODY.replaceFirst("\"" + field + "\": \"[^\"]*\"", "\"" + field + "\": \" \"");

            assertThat(handler.handle("m-1", body)).as(field).isFalse();
        }

        verify(service, never()).receive(any());
    }

    @Test
    void 컬럼보다_긴_값이면_서비스를_부르지_않는다() {
        String body = BODY.replace("\"218001\"", "\"" + "1".repeat(51) + "\"");

        assertThat(handler.handle("m-1", body)).isFalse();
        verify(service, never()).receive(any());
    }

    @Test
    void 발생_시각_형식이_틀리면_서비스를_부르지_않는다() {
        String body = BODY.replace("2026-11-20T10:15:00+09:00", "2026/11/20 10:15:00");

        assertThat(handler.handle("m-1", body)).isFalse();
        verify(service, never()).receive(any());
    }

    @Test
    void 저장_중_오류는_밖으로_던진다() {
        given(service.receive(any())).willThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> handler.handle("m-1", BODY)).isInstanceOf(IllegalStateException.class);
    }

    private DisasterAlert alert() {
        return mock(DisasterAlert.class);
    }
}
