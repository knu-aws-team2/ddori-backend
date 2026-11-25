package com.knuawsteam2.backend.training;

import java.util.List;

public record TrainingQuestionResponse(
        Long id,
        int questionOrder,
        QuestionType type,
        String question,
        List<String> options,
        List<String> answer,
        String explanation) {
}
