package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.Guardian;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ChildAlertServiceTest {

    static final Instant NOW = Instant.parse("2026-11-27T09:00:00Z");
    static final Instant RECENT_SINCE = NOW.minus(ChildAlertService.RECENT_PERIOD);

    private Child child(String region, Instant createdAt) {
        Child child = new Child(new Guardian("g1", "pw", "김보호"), "김아이", region);
        ReflectionTestUtils.setField(child, "createdAt", createdAt);
        return child;
    }

    private DisasterAlert alert(String region, Instant issuedAt) {
        return new DisasterAlert(new DisasterMessage("SN-1", "원문", region, "긴급재난", "지진", issuedAt));
    }

    @Test
    void 등록_시각이_7일보다_최근이면_등록_시각이_하한이다() {
        Instant registeredAt = NOW.minus(Duration.ofHours(1));
        Child child = child("대구광역시 북구", registeredAt);

        assertThat(ChildAlertService.receivedSince(child, RECENT_SINCE)).isEqualTo(registeredAt);
    }

    @Test
    void 등록_시각이_7일보다_이전이면_7일_전_시각이_하한이다() {
        Child child = child("대구광역시 북구", NOW.minus(Duration.ofDays(30)));

        assertThat(ChildAlertService.receivedSince(child, RECENT_SINCE)).isEqualTo(RECENT_SINCE);
    }

    @Test
    void 등록_시각이_없으면_7일_전_시각을_하한으로_쓴다() {
        Child child = child("대구광역시 북구", null);

        assertThat(ChildAlertService.receivedSince(child, RECENT_SINCE)).isEqualTo(RECENT_SINCE);
        assertThat(ChildAlertService.isIssuedOnOrAfterRegistration(
                alert("대구광역시 북구", NOW.minus(Duration.ofDays(1))), child)).isTrue();
    }

    @Test
    void 등록_시각_이전_발송은_제외하고_같은_시각과_이후는_포함한다() {
        Instant registeredAt = NOW.minus(Duration.ofMinutes(30));
        Child child = child("대구광역시 북구", registeredAt);

        assertThat(ChildAlertService.isReceivedBy(
                alert("대구광역시 북구", registeredAt.minusNanos(1)), child, RECENT_SINCE)).isFalse();
        assertThat(ChildAlertService.isReceivedBy(
                alert("대구광역시 북구", registeredAt), child, RECENT_SINCE)).isTrue();
        assertThat(ChildAlertService.isReceivedBy(
                alert("대구광역시 북구", registeredAt.plusSeconds(1)), child, RECENT_SINCE)).isTrue();
    }

    @Test
    void 지역이_없거나_다르면_등록_이후_알림도_제외한다() {
        Instant registeredAt = NOW.minus(Duration.ofHours(1));
        DisasterAlert alert = alert("대구광역시 북구", NOW);

        assertThat(ChildAlertService.isReceivedBy(alert, child(null, registeredAt), RECENT_SINCE)).isFalse();
        assertThat(ChildAlertService.isReceivedBy(alert, child("부산광역시 북구", registeredAt), RECENT_SINCE)).isFalse();
    }
}
