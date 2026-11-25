package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 섹션 안의 훈련 단계(레슨). step 순서대로 학습 경로에 놓인다.
 * topic은 추후 AI 문제 생성(#44)에서 Knowledge Base 근거 검색어로 쓴다.
 */
@Entity
@Table(name = "training_lesson")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TrainingLesson extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id")
    private TrainingSection section;

    private int step;

    private String title;

    private String topic;

    public TrainingLesson(TrainingSection section, int step, String title, String topic) {
        this.section = section;
        this.step = step;
        this.title = title;
        this.topic = topic;
    }
}
