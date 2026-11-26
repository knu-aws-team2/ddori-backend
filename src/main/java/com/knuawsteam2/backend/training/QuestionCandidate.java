package com.knuawsteam2.backend.training;

import java.util.List;

/** 검증을 통과한 문제 후보와 그 근거 출처. */
public record QuestionCandidate(
        QuestionType type,
        String question,
        List<String> options,
        List<String> answer,
        String explanation,
        String sourceId,
        String sourceUri,
        String sourceQuote,
        double relevanceScore) {}
