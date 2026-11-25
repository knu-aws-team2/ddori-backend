package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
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
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 검수를 통과한 훈련 문제 한 건. 레슨당 4개씩 저장한다.
 * 검수 상태와 난이도 컬럼은 두지 않는다. answer는 options에 있는 문자열 그대로이고,
 * 순서 맞추기(ORDERING)는 answer가 올바른 순서다. 정답 위치가 드러나지 않게 options는 내려줄 때 섞는다.
 */
@Entity
@Table(name = "training_question")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TrainingQuestion extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id")
    private TrainingLesson lesson;

    private int questionOrder;

    @Enumerated(EnumType.STRING)
    private QuestionType type;

    @Column(columnDefinition = "TEXT")
    private String question;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> options;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> answer;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    private String sourceId;

    @Column(columnDefinition = "TEXT")
    private String sourceQuote;

    public TrainingQuestion(
            TrainingLesson lesson,
            int questionOrder,
            QuestionType type,
            String question,
            List<String> options,
            List<String> answer,
            String explanation,
            String sourceId,
            String sourceQuote) {
        this.lesson = lesson;
        this.questionOrder = questionOrder;
        this.type = type;
        this.question = question;
        this.options = List.copyOf(options);
        this.answer = List.copyOf(answer);
        this.explanation = explanation;
        this.sourceId = sourceId;
        this.sourceQuote = sourceQuote;
    }
}
