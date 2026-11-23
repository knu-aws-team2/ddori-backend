package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
@RecordApplicationEvents
class AlertReplyServiceTest {

    static final ReplyLocation LOCATION = new ReplyLocation(35.8858, 128.5828, 25.0);

    @Autowired
    AlertReplyService alertReplyService;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    DisasterAlertRepository disasterAlertRepository;

    @Autowired
    ApplicationEvents events;

    Child child;
    DisasterAlert alert;

    @BeforeEach
    void setUp() {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        alert = disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-1", "원문", "대구광역시 북구", "긴급재난", "지진", Instant.now())));
    }

    @Test
    void 처음_응답하면_이벤트를_한_번_발행한다() {
        alertReplyService.reply(child.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.SAFE, null));

        assertThat(events.stream(AlertReplySavedEvent.class))
                .containsExactly(new AlertReplySavedEvent(alert.getId(), child.getId(), ReplyStatus.SAFE, true));
    }

    @Test
    void 값이_바뀌면_이벤트를_발행한다() {
        alertReplyService.reply(child.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.SAFE, null));
        alertReplyService.reply(child.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.HELP, LOCATION));

        assertThat(events.stream(AlertReplySavedEvent.class)).hasSize(2)
                .last().isEqualTo(new AlertReplySavedEvent(alert.getId(), child.getId(), ReplyStatus.HELP, true));
    }

    @Test
    void 같은_값이면_이벤트를_발행하지_않는다() {
        alertReplyService.reply(child.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.SAFE, null));
        alertReplyService.reply(child.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.SAFE, null));

        assertThat(events.stream(AlertReplySavedEvent.class)).hasSize(1);
    }

    @Test
    void 위치_없는_HELP_재전송은_이벤트를_발행하지_않는다() {
        alertReplyService.reply(child.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.HELP, LOCATION));
        alertReplyService.reply(child.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.HELP, null));

        assertThat(events.stream(AlertReplySavedEvent.class)).hasSize(1);
    }

    @Test
    void HELP_위치만_바뀌면_상태_변경이_아닌_이벤트를_발행한다() {
        alertReplyService.reply(child.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.HELP, LOCATION));
        alertReplyService.reply(child.getId(), alert.getId(),
                new AlertReplyRequest(ReplyStatus.HELP, new ReplyLocation(35.8859, 128.5829, 20.0)));

        assertThat(events.stream(AlertReplySavedEvent.class)).containsExactly(
                new AlertReplySavedEvent(alert.getId(), child.getId(), ReplyStatus.HELP, true),
                new AlertReplySavedEvent(alert.getId(), child.getId(), ReplyStatus.HELP, false));
    }
}
