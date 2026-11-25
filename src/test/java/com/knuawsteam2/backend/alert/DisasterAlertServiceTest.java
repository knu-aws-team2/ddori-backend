package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.config.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@DataJpaTest
@RecordApplicationEvents
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class, DisasterAlertService.class, AlertReminderService.class, ReminderConfig.class})
class DisasterAlertServiceTest {

    @Autowired
    DisasterAlertService disasterAlertService;

    @Autowired
    DisasterAlertRepository disasterAlertRepository;

    @Autowired
    ApplicationEvents events;

    @Autowired
    EntityManager em;

    @Test
    void 새_재난문자를_받으면_재난_알림을_만든다() {
        DisasterMessage message = message("218001");

        DisasterAlertService.ReceiveResult result = disasterAlertService.receive(message);

        assertThat(result.created()).isTrue();
        DisasterAlert alert = disasterAlertRepository.findById(result.alert().getId()).orElseThrow();
        assertThat(alert.getSerialNumber()).isEqualTo("218001");
        assertThat(alert.getMessage()).isEqualTo(message.message());
        assertThat(alert.getRegionName()).isEqualTo("대구광역시 북구");
        assertThat(alert.getEmergencyStep()).isEqualTo("긴급재난");
        assertThat(alert.getDisasterType()).isEqualTo("지진");
        assertThat(alert.getIssuedAt()).isEqualTo(message.issuedAt());
        assertThat(alert.getCreatedAt()).isNotNull();
    }

    @Test
    void 같은_일련번호의_재난문자는_알림을_다시_만들지_않는다() {
        DisasterAlertService.ReceiveResult first = disasterAlertService.receive(message("218001"));

        DisasterAlertService.ReceiveResult second = disasterAlertService.receive(message("218001"));

        assertThat(second.created()).isFalse();
        assertThat(second.alert().getId()).isEqualTo(first.alert().getId());
        assertThat(disasterAlertRepository.count()).isEqualTo(1);
    }

    @Test
    void 일련번호가_다르면_각각_알림을_만든다() {
        disasterAlertService.receive(message("218001"));
        disasterAlertService.receive(message("218002"));

        assertThat(disasterAlertRepository.count()).isEqualTo(2);
    }

    @Test
    void 새_알림은_변환_대기_상태다() {
        var result = disasterAlertService.receive(message("218101"));

        assertThat(result.alert().getConversionStatus()).isEqualTo(ConversionStatus.PENDING);
    }

    @Test
    void 새_알림을_만들_때만_생성_이벤트를_한_번_발행한다() {
        disasterAlertService.receive(message("218102"));
        disasterAlertService.receive(message("218102"));

        assertThat(events.stream(DisasterAlertCreatedEvent.class)).hasSize(1)
                .first().extracting(DisasterAlertCreatedEvent::alertId).isNotNull();
    }

    @Test
    void 변환을_완료하면_문장과_단어_풀이가_저장된다() {
        Long id = disasterAlertService.receive(message("218103")).alert().getId();
        var easy = new EasyMessage("땅이 흔들리고 있어요.", List.of(new Term("낙하물", "위에서 떨어지는 물건")));

        disasterAlertService.completeConversion(id, easy, "fake");
        em.flush();
        em.clear();

        DisasterAlert a = disasterAlertRepository.findById(id).orElseThrow();
        assertThat(a.getConversionStatus()).isEqualTo(ConversionStatus.DONE);
        assertThat(a.getEasyMessage()).isEqualTo("땅이 흔들리고 있어요.");
        assertThat(a.getTerms()).containsExactly(new Term("낙하물", "위에서 떨어지는 물건"));
        assertThat(a.getConvertedBy()).isEqualTo("fake");
    }

    @Test
    void 변환에_실패하면_FAILED가_된다() {
        Long id = disasterAlertService.receive(message("218104")).alert().getId();

        disasterAlertService.failConversion(id);
        em.flush();
        em.clear();

        DisasterAlert a = disasterAlertRepository.findById(id).orElseThrow();
        assertThat(a.getConversionStatus()).isEqualTo(ConversionStatus.FAILED);
        assertThat(a.getEasyMessage()).isNull();
    }

    @Test
    void 이미_끝난_알림의_상태는_바꾸지_않는다() {
        Long doneId = disasterAlertService.receive(message("218105")).alert().getId();
        Long failedId = disasterAlertService.receive(message("218106")).alert().getId();
        var easy = new EasyMessage("땅이 흔들리고 있어요.", List.of());

        disasterAlertService.completeConversion(doneId, easy, "fake");
        disasterAlertService.failConversion(doneId);
        disasterAlertService.failConversion(failedId);
        disasterAlertService.completeConversion(failedId, easy, "fake");
        em.flush();
        em.clear();

        DisasterAlert done = disasterAlertRepository.findById(doneId).orElseThrow();
        assertThat(done.getConversionStatus()).isEqualTo(ConversionStatus.DONE);
        DisasterAlert failed = disasterAlertRepository.findById(failedId).orElseThrow();
        assertThat(failed.getConversionStatus()).isEqualTo(ConversionStatus.FAILED);
        assertThat(failed.getEasyMessage()).isNull();
    }

    @Test
    void 없는_알림이면_아무것도_하지_않는다() {
        var easy = new EasyMessage("땅이 흔들리고 있어요.", List.of());

        assertThatCode(() -> disasterAlertService.completeConversion(999999L, easy, "fake"))
                .doesNotThrowAnyException();
        assertThatCode(() -> disasterAlertService.failConversion(999999L)).doesNotThrowAnyException();
    }

    private DisasterMessage message(String serialNumber) {
        return new DisasterMessage(
                serialNumber,
                "[행정안전부] 대구 북구 북쪽 4km 지역 규모 3.5 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
                "대구광역시 북구",
                "긴급재난",
                "지진",
                Instant.parse("2026-11-20T01:15:00Z"));
    }
}
