package com.knuawsteam2.backend.alert;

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
 * 재난문자의 재난 종류(DST_SE_NM) → 행동 카드 묶음 대응표의 한 줄. 예: 호우 → 비·물
 * 재난 종류가 기본 키라서 한 재난 종류는 묶음 하나에만 붙는다.
 */
@Entity
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ActionCardGroupDisasterType {

    @Id
    private String disasterType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id")
    private ActionCardGroup cardGroup;
}
