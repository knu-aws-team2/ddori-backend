package com.knuawsteam2.backend.training;

/** 문제 후보를 거절한 이유. DUPLICATE는 후보 서비스가 쓴다. */
public enum RejectionReason {
    INVALID_FORMAT,
    FORBIDDEN_CHARACTER,
    NO_HANGUL,
    TOO_LONG,
    SOURCE_QUOTE_NOT_FOUND,
    SOURCE_QUOTE_TOO_SHORT,
    SOURCE_QUOTE_METADATA,
    MIXED_SOURCES,
    SOURCE_UNKNOWN,
    DUPLICATE
}
