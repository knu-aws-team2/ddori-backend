package com.knuawsteam2.backend.training;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * 배지 마스터. section이 null이면 공통 배지(예: 준비 새싹), 있으면 해당 섹션의 재난 배지다.
 * 초기 배지 5종은 Flyway(V12__add_training_completion_rewards.sql)로 넣고 애플리케이션은 읽기만 한다.
 */
@Entity
@Table(name = "badge")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Badge {

    @Id
    private Long id;

    private String code;

    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id")
    private TrainingSection section;

    private int requiredLessonCount;
}
