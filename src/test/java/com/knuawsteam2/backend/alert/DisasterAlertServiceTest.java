package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.config.JpaAuditingConfig;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class, DisasterAlertService.class})
class DisasterAlertServiceTest {

    @Autowired
    DisasterAlertService disasterAlertService;

    @Autowired
    DisasterAlertRepository disasterAlertRepository;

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
