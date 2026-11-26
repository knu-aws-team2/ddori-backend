package com.knuawsteam2.backend.qa;

/** 근거 있는 답을 못 낸 원인. 로그에만 쓴다. */
public enum NotGroundedReason {
    NO_CHUNKS,
    LOW_SCORE,
    MODEL_NOT_GROUNDED,
    INVALID_ANSWER,
    NO_VALID_QUOTE,
    GUARDRAIL_BLOCKED,
    SAFETY_BLOCKED
}
