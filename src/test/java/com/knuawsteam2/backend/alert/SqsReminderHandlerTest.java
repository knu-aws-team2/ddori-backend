package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class SqsReminderHandlerTest {

    @Mock
    AlertReminderService service;

    SqsReminderHandler handler;

    @BeforeEach
    void setUp() {
        handler = new SqsReminderHandler(JsonMapper.builder().build(), service);
    }

    @Test
    void 본문을_읽어_해당_회차_재알림을_처리한다() {
        handler.handle("m-1", "{\"alertId\":3,\"round\":1}");

        verify(service).fire(eq(3L), eq(1), any());
    }

    @Test
    void 잘못된_본문이면_처리하지_않고_정상으로_돌아온다() {
        String[] bodies = {
            null, "", " ", "{not json", "null", "[]", "{}",
            "{\"round\":1}", "{\"alertId\":3}",
            "{\"alertId\":3,\"round\":\"one\"}", "{\"alertId\":\"x\",\"round\":1}",
            "{\"alertId\":3,\"round\":1.5}", "{\"alertId\":3,\"round\":99999999999}"
        };
        for (String body : bodies) {
            handler.handle("m-1", body);
        }

        verify(service, never()).fire(anyLong(), anyInt(), any());
    }

    @Test
    void 처리_중_오류는_밖으로_던진다() {
        given(service.fire(eq(3L), eq(1), any())).willThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> handler.handle("m-1", "{\"alertId\":3,\"round\":1}"))
                .isInstanceOf(IllegalStateException.class);
    }
}
