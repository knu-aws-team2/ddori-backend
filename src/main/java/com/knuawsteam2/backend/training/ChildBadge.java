package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.account.Child;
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
 * 아이별 배지 획득 사실(Fact) 기록.
 * 한 번 받은 배지는 섹션에 새 레슨이 추가되어도 유지되며, (child_id, badge_id) 유니크로 중복 지급을 막는다.
 */
@Entity
@Table(name = "child_badge")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChildBadge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "child_id")
    private Child child;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "badge_id")
    private Badge badge;

    private Instant earnedAt;

    public ChildBadge(Child child, Badge badge, Instant earnedAt) {
        this.child = child;
        this.badge = badge;
        this.earnedAt = earnedAt;
    }
}
