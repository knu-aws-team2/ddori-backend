package com.knuawsteam2.backend.training;

/** 총 포인트로 계산한 아이의 훈련 레벨과 칭호. DB에 저장하지 않고 조회 시점에 계산한다. */
public record TrainingLevel(int level, String title) {
}
