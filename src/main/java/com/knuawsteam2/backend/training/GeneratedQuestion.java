package com.knuawsteam2.backend.training;

import java.util.List;

/** 생성기가 돌려주는 문제 후보. 검증 전이라 리스트는 null일 수 있다. */
public record GeneratedQuestion(
        QuestionType type,
        String question,
        List<String> options,
        List<String> answer,
        String explanation,
        List<String> sourceQuotes) {}
