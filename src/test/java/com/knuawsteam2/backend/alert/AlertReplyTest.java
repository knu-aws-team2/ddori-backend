package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.account.Child;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AlertReplyTest {

    private final Instant t0 = Instant.parse("2026-11-23T01:00:00Z");
    private final Instant t1 = t0.plusSeconds(60);
    private final Child child = new Child(null, "하늘", "대구광역시 북구");
    private final DisasterAlert alert = new DisasterAlert(
            new DisasterMessage("1", "메시지", "대구광역시 북구", "긴급재난", "지진", t0));

    private AlertReply helpWithLocation() {
        return new AlertReply(child, alert, ReplyStatus.HELP, new ReplyLocation(35.0, 128.0, 10.0), t0);
    }

    @Test
    void 처음_SAFE면_위치_없이_만든다() {
        AlertReply reply = new AlertReply(child, alert, ReplyStatus.SAFE, new ReplyLocation(35.0, 128.0, 10.0), t0);

        assertThat(reply.getLocation()).isNull();
        assertThat(reply.getRespondedAt()).isEqualTo(t0);
    }

    @Test
    void HELP에서_SAFE로_바꾸면_위치를_지운다() {
        AlertReply reply = helpWithLocation();

        ReplyChange change = reply.change(ReplyStatus.SAFE, null, t1);

        assertThat(change).isEqualTo(ReplyChange.STATUS_CHANGED);
        assertThat(reply.getStatus()).isEqualTo(ReplyStatus.SAFE);
        assertThat(reply.getLocation()).isNull();
        assertThat(reply.getRespondedAt()).isEqualTo(t1);
    }

    @Test
    void 위치_없는_HELP는_이전_위치를_남긴다() {
        AlertReply reply = helpWithLocation();

        ReplyChange change = reply.change(ReplyStatus.HELP, null, t1);

        assertThat(change).isEqualTo(ReplyChange.UNCHANGED);
        assertThat(reply.getLocation()).isEqualTo(new ReplyLocation(35.0, 128.0, 10.0));
        assertThat(reply.getRespondedAt()).isEqualTo(t0);
    }

    @Test
    void HELP_위치를_새_값으로_바꾼다() {
        AlertReply reply = helpWithLocation();

        ReplyChange change = reply.change(ReplyStatus.HELP, new ReplyLocation(36.0, 129.0, null), t1);

        assertThat(change).isEqualTo(ReplyChange.LOCATION_UPDATED);
        assertThat(reply.getLocation()).isEqualTo(new ReplyLocation(36.0, 129.0, null));
        assertThat(reply.getRespondedAt()).isEqualTo(t1);
    }

    @Test
    void 같은_값이면_바꾸지_않는다() {
        AlertReply reply = new AlertReply(child, alert, ReplyStatus.SAFE, null, t0);

        ReplyChange change = reply.change(ReplyStatus.SAFE, null, t1);

        assertThat(change).isEqualTo(ReplyChange.UNCHANGED);
        assertThat(reply.getRespondedAt()).isEqualTo(t0);
    }

    @Test
    void SAFE에서_위치_없는_HELP로_바꾼다() {
        AlertReply reply = new AlertReply(child, alert, ReplyStatus.SAFE, null, t0);

        ReplyChange change = reply.change(ReplyStatus.HELP, null, t1);

        assertThat(change).isEqualTo(ReplyChange.STATUS_CHANGED);
        assertThat(reply.getStatus()).isEqualTo(ReplyStatus.HELP);
        assertThat(reply.getLocation()).isNull();
        assertThat(reply.getRespondedAt()).isEqualTo(t1);
    }
}
