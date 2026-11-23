package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.global.config.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class AlertReplyRepositoryTest {

    private static final String INSERT = """
            INSERT INTO alert_reply (child_id, alert_id, status, latitude, longitude, responded_at, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, now(), now(), now())
            """;

    @Autowired
    AlertReplyRepository alertReplyRepository;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbcTemplate;

    Child child;
    DisasterAlert alert;
    Instant now = Instant.parse("2026-11-23T01:00:00Z");

    @BeforeEach
    void setUp() {
        Guardian guardian = new Guardian("guardian1", "encoded", "보호자");
        em.persist(guardian);
        child = new Child(guardian, "하늘", "대구광역시 북구");
        em.persist(child);
        alert = new DisasterAlert(new DisasterMessage("218001", "메시지", "대구광역시 북구", "긴급재난", "지진", now));
        em.persist(alert);
        em.flush();
    }

    @Test
    void 응답을_저장하고_아이와_알림으로_찾는다() {
        alertReplyRepository.save(
                new AlertReply(child, alert, ReplyStatus.HELP, new ReplyLocation(35.8858, 128.5828, 25.0), now));
        em.flush();
        em.clear();

        AlertReply found = alertReplyRepository.findByChildIdAndAlertId(child.getId(), alert.getId()).orElseThrow();

        assertThat(found.getStatus()).isEqualTo(ReplyStatus.HELP);
        assertThat(found.getLocation()).isEqualTo(new ReplyLocation(35.8858, 128.5828, 25.0));
        assertThat(found.getRespondedAt()).isEqualTo(now);
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void 같은_아이_같은_알림에_두_줄은_저장할_수_없다() {
        alertReplyRepository.saveAndFlush(new AlertReply(child, alert, ReplyStatus.SAFE, null, now));

        assertThatThrownBy(() ->
                alertReplyRepository.saveAndFlush(new AlertReply(child, alert, ReplyStatus.HELP, null, now)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void SAFE에_위도가_있으면_DB가_거절한다() {
        assertThatThrownBy(() -> jdbcTemplate.update(INSERT, child.getId(), alert.getId(), "SAFE", 35.0, 128.0))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 위도만_있고_경도가_없으면_DB가_거절한다() {
        assertThatThrownBy(() -> jdbcTemplate.update(INSERT, child.getId(), alert.getId(), "HELP", 35.0, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
