package com.knuawsteam2.backend.training;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * 훈련 섹션 (재난 유형 1개 = 섹션 1개). 예: 지진, 비와 물, 불, 더위.
 * 4개 섹션은 Flyway 초기 데이터(V11__seed_training_data.sql)로 넣고 애플리케이션은 읽기만 한다.
 */
@Entity
@Table(name = "training_section")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TrainingSection {

    @Id
    private Long id;

    private String code;

    private String title;

    private String disasterGroup;

    private int displayOrder;
}
