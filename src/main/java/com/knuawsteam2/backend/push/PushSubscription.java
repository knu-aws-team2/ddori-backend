package com.knuawsteam2.backend.push;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 기기별 Web Push 구독 정보.
 * 한 사용자가 여러 기기를 쓸 수 있고, 한 기기(endpoint)는 항상 아이 또는 보호자 한 명의 소유다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PushSubscription extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String endpoint;

    @Column(nullable = false)
    private String p256dh;

    @Column(nullable = false)
    private String auth;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "child_id")
    private Child child;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "guardian_id")
    private Guardian guardian;

    private PushSubscription(String endpoint, String p256dh, String auth, Child child, Guardian guardian) {
        this.endpoint = endpoint;
        this.p256dh = p256dh;
        this.auth = auth;
        this.child = child;
        this.guardian = guardian;
    }

    public static PushSubscription forChild(Child child, String endpoint, String p256dh, String auth) {
        return new PushSubscription(endpoint, p256dh, auth, child, null);
    }

    public static PushSubscription forGuardian(Guardian guardian, String endpoint, String p256dh, String auth) {
        return new PushSubscription(endpoint, p256dh, auth, null, guardian);
    }
}
