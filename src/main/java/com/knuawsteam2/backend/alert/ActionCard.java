package com.knuawsteam2.backend.alert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * 묶음 안의 행동 카드 한 장. 아이에게는 step 순서대로 sentence만 보여 준다.
 * 근거 원문(sourceQuote)과 출처(sourceUrl)는 검수와 출처 표시를 위해 함께 저장한다.
 */
@Entity
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ActionCard {

    @Id
    private Long id;

    // 카드 쪽이 "N"이라 외래 키(group_id)는 action_card 테이블에 있다.
    // 필드 이름을 group으로 하지 않은 이유: GROUP은 SQL·JPQL 예약어(GROUP BY)라 쿼리를 쓸 때 헷갈린다.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id")
    private ActionCardGroup cardGroup;

    private int step;

    @Column(columnDefinition = "TEXT")
    private String sentence;

    @Column(columnDefinition = "TEXT")
    private String sourceQuote;

    @Column(columnDefinition = "TEXT")
    private String sourceUrl;
}
