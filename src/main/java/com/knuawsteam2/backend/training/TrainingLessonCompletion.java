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
 * 아이별 레슨 완료 사실(Fact) 기록.
 * 학습 경로의 완료·가능·잠김 상태와 섹션 진행률은 이 완료 기록을 바탕으로 조회 시점에 계산한다.
 */
@Entity
@Table(name = "training_lesson_completion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TrainingLessonCompletion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "child_id")
    private Child child;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id")
    private TrainingLesson lesson;

    private int pointsEarned;

    private Instant completedAt;

    public TrainingLessonCompletion(Child child, TrainingLesson lesson, int pointsEarned, Instant completedAt) {
        this.child = child;
        this.lesson = lesson;
        this.pointsEarned = pointsEarned;
        this.completedAt = completedAt;
    }
}
