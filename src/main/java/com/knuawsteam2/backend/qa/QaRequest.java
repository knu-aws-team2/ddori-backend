package com.knuawsteam2.backend.qa;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record QaRequest(

        @NotBlank(message = "질문을 입력해 주세요.")
        @Size(max = 200, message = "질문은 200자 이하여야 해요.")
        String question
) {

    public QaRequest {
        if (question != null) {
            question = question.strip();
        }
    }
}
