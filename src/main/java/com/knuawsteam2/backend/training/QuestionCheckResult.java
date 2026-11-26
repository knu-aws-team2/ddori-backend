package com.knuawsteam2.backend.training;

/** 검증 결과. 통과하면 candidate, 거절하면 reason이 채워진다. */
public record QuestionCheckResult(QuestionCandidate candidate, RejectionReason reason) {

    public static QuestionCheckResult accepted(QuestionCandidate candidate) {
        return new QuestionCheckResult(candidate, null);
    }

    public static QuestionCheckResult rejected(RejectionReason reason) {
        return new QuestionCheckResult(null, reason);
    }

    public boolean isAccepted() {
        return candidate != null;
    }
}
