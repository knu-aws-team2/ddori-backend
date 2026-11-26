package com.knuawsteam2.backend.training;

/** 유형별로 만들 문제 수. */
public record QuestionCounts(int ox, int multipleChoice, int ordering) {

    public int of(QuestionType type) {
        return switch (type) {
            case OX -> ox;
            case MULTIPLE_CHOICE -> multipleChoice;
            case ORDERING -> ordering;
        };
    }

    public int total() {
        return ox + multipleChoice + ordering;
    }
}
