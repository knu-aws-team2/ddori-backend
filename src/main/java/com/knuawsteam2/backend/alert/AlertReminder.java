package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 재알림 대상 아이. 알림을 저장할 때 지역이 맞는 아이마다 한 줄씩 만든다.
 * 재알림을 보낼 때마다 횟수와 시각이 올라간다.
 */
@Entity
@Table(name = "alert_reminder")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlertReminder extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alert_id")
    private DisasterAlert alert;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "child_id")
    private Child child;

    private short remindCount;

    /** 첫 재알림 시각. 재알림 전에는 null. */
    private Instant noResponseAt;

    private Instant lastRemindedAt;

    public AlertReminder(DisasterAlert alert, Child child) {
        this.alert = alert;
        this.child = child;
    }

    /**
     * 재알림 횟수를 round 로 올린다. 이미 그 회차 이상이면 아무것도 바꾸지 않고 false 를 돌려준다.
     */
    public boolean remind(int round, Instant now) {
        if (round <= remindCount) {
            return false;
        }
        this.remindCount = (short) round;
        this.lastRemindedAt = now;
        if (this.noResponseAt == null) {
            this.noResponseAt = now;
        }
        return true;
    }
}
