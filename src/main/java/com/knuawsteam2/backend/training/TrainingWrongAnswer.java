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
 * 아이별 오답 기록. 추후 AI 맞춤 복습(REVIEW-01)에서 약점 문제를 고를 때 쓴다.
 * 같은 문제를 다시 틀리면 행을 늘리지 않고 wrongCount와 lastWrongAt을 갱신한다.
 */
@Entity
@Table(name = "training_wrong_answer")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TrainingWrongAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "child_id")
    private Child child;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id")
    private TrainingQuestion question;

    private int wrongCount;

    private Instant lastWrongAt;

    public TrainingWrongAnswer(Child child, TrainingQuestion question, Instant wrongAt) {
        this.child = child;
        this.question = question;
        this.wrongCount = 1;
        this.lastWrongAt = wrongAt;
    }

    public void recordAgain(Instant wrongAt) {
        this.wrongCount++;
        this.lastWrongAt = wrongAt;
    }
}
