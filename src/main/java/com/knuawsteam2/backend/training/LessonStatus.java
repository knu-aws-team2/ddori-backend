package com.knuawsteam2.backend.training;

/** 아이 학습 경로에서 각 레슨의 진행 상태. DB에 저장하지 않고 완료 기록으로 계산한다. */
public enum LessonStatus {
    /** 이미 완료한 레슨 */
    COMPLETED,
    /** 아직 완료하지 않은 레슨 중 가장 앞선 단계(지금 풀 수 있음) */
    AVAILABLE,
    /** 앞선 레슨을 아직 끝내지 않아 잠긴 단계 */
    LOCKED
}
