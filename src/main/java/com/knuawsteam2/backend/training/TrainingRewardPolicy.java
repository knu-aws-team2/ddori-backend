package com.knuawsteam2.backend.training;

/**
 * 훈련 레슨 완료 시 포인트와 레벨을 계산하는 순수 도메인 규칙.
 * 포인트는 최초 완료 시 처음 틀린 문제 수에 따라 차등 지급하고, 레벨은 총 포인트 30P당 1씩 오른다.
 */
public final class TrainingRewardPolicy {

    public static final String FIRST_TRAINING_BADGE_CODE = "FIRST_TRAINING";
    public static final int POINTS_PERFECT = 15;
    public static final int POINTS_ONE_WRONG = 10;
    public static final int POINTS_TWO_OR_MORE_WRONG = 8;
    public static final int POINTS_PER_LEVEL = 30;

    private TrainingRewardPolicy() {
    }

    public static int calculatePoints(int wrongQuestionCount) {
        if (wrongQuestionCount <= 0) {
            return POINTS_PERFECT;
        }
        if (wrongQuestionCount == 1) {
            return POINTS_ONE_WRONG;
        }
        return POINTS_TWO_OR_MORE_WRONG;
    }

    public static TrainingLevel calculateLevel(int totalPoints) {
        int safePoints = Math.max(0, totalPoints);
        int level = (safePoints / POINTS_PER_LEVEL) + 1;
        String title = switch (level) {
            case 1 -> "새싹 대원";
            case 2 -> "꼬마 대원";
            case 3 -> "용감한 대원";
            case 4 -> "든든한 대원";
            default -> "안전 지킴이";
        };
        return new TrainingLevel(level, title);
    }
}
