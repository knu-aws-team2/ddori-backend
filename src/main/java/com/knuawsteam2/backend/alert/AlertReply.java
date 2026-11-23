package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 아이가 재난 알림에 보낸 응답. (아이, 알림)마다 한 줄이고, 마지막 값이 지금 상태다.
 * 위치는 "도와줘요"(HELP)에만 붙는다.
 */
@Entity
@Table(name = "alert_reply")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlertReply extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "child_id")
    private Child child;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alert_id")
    private DisasterAlert alert;

    @Enumerated(EnumType.STRING)
    private ReplyStatus status;

    private Double latitude;

    private Double longitude;

    private Double accuracyMeters;

    private Instant respondedAt;

    /** SAFE 면 위치는 받아도 저장하지 않는다. */
    public AlertReply(Child child, DisasterAlert alert, ReplyStatus status, ReplyLocation location, Instant now) {
        this.child = child;
        this.alert = alert;
        this.status = status;
        applyLocation(status == ReplyStatus.HELP ? location : null);
        this.respondedAt = now;
    }

    /**
     * 응답을 바꾼다. SAFE 는 위치를 지우고, 위치 없는 HELP 는 이전 위치를 남긴다.
     * 결과가 이전과 같으면 아무것도 바꾸지 않고 {@link ReplyChange#UNCHANGED} 를 돌려준다.
     */
    public ReplyChange change(ReplyStatus status, ReplyLocation location, Instant now) {
        ReplyLocation next;
        if (status == ReplyStatus.SAFE) {
            next = null;
        } else if (location != null) {
            next = location;
        } else {
            next = getLocation();
        }
        if (this.status == status && Objects.equals(getLocation(), next)) {
            return ReplyChange.UNCHANGED;
        }
        ReplyChange change = this.status == status ? ReplyChange.LOCATION_UPDATED : ReplyChange.STATUS_CHANGED;
        this.status = status;
        applyLocation(next);
        this.respondedAt = now;
        return change;
    }

    /** 위도가 없으면 위치가 없는 것이다. */
    public ReplyLocation getLocation() {
        if (latitude == null) {
            return null;
        }
        return new ReplyLocation(latitude, longitude, accuracyMeters);
    }

    private void applyLocation(ReplyLocation location) {
        if (location == null) {
            this.latitude = null;
            this.longitude = null;
            this.accuracyMeters = null;
        } else {
            this.latitude = location.latitude();
            this.longitude = location.longitude();
            this.accuracyMeters = location.accuracyMeters();
        }
    }
}
