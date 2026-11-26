package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.guardian.GuardianEventEmitters;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AlertReceivedStreamListenerTest {

    static final Instant ISSUED_AT = Instant.parse("2026-11-26T05:46:00Z");

    AlertReminderRepository alertReminderRepository;
    GuardianEventEmitters emitters;
    AlertReceivedStreamListener listener;

    @BeforeEach
    void setUp() {
        alertReminderRepository = mock(AlertReminderRepository.class);
        emitters = mock(GuardianEventEmitters.class);
        listener = new AlertReceivedStreamListener(alertReminderRepository, emitters);
    }

    private static DisasterMessage message() {
        return new DisasterMessage("SN-UNIT-1", "원문", "대구광역시 북구", "긴급재난", "지진", ISSUED_AT);
    }

    private static AlertReminder reminder(Long guardianId, Long childId) {
        Guardian guardian = new Guardian("g-" + guardianId, "pw", "보호자" + guardianId);
        ReflectionTestUtils.setField(guardian, "id", guardianId);
        Child child = new Child(guardian, "아이" + childId, "대구광역시 북구");
        ReflectionTestUtils.setField(child, "id", childId);
        DisasterAlert alert = new DisasterAlert(message());
        ReflectionTestUtils.setField(alert, "id", 10L);
        return new AlertReminder(alert, child);
    }

    @Test
    void childIds가_역순으로_조회되어도_오름차순으로_정렬해_보낸다() {
        when(alertReminderRepository.findAllWithGuardianByAlertId(10L)).thenReturn(List.of(
                reminder(1L, 30L),
                reminder(1L, 10L),
                reminder(1L, 20L)));

        listener.onAlertCreated(new DisasterAlertCreatedEvent(10L, message()));

        verify(emitters).send(
                1L,
                AlertReceivedStreamListener.EVENT_NAME,
                new AlertReceivedMessage(10L, "지진", ISSUED_AT, List.of(10L, 20L, 30L)));
    }

    @Test
    void 한_보호자_전송이_실패해도_다른_보호자에게는_정상_전달한다() {
        when(alertReminderRepository.findAllWithGuardianByAlertId(10L)).thenReturn(List.of(
                reminder(1L, 100L),
                reminder(2L, 200L)));
        doThrow(new RuntimeException("전송 실패"))
                .when(emitters).send(eq(1L), eq(AlertReceivedStreamListener.EVENT_NAME), any());

        assertThatCode(() -> listener.onAlertCreated(new DisasterAlertCreatedEvent(10L, message())))
                .doesNotThrowAnyException();

        verify(emitters).send(
                2L,
                AlertReceivedStreamListener.EVENT_NAME,
                new AlertReceivedMessage(10L, "지진", ISSUED_AT, List.of(200L)));
    }

    @Test
    void 대상_조회가_실패해도_예외를_던지지_않고_건너뛴다() {
        when(alertReminderRepository.findAllWithGuardianByAlertId(10L))
                .thenThrow(new RuntimeException("DB 장애"));

        assertThatCode(() -> listener.onAlertCreated(new DisasterAlertCreatedEvent(10L, message())))
                .doesNotThrowAnyException();

        verify(emitters, never()).send(any(), any(), any());
    }
}
