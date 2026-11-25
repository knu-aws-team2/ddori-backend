package com.knuawsteam2.backend.training;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record CompleteLessonRequest(
        @NotNull(message = "틀린 문제 목록을 배열로 보내 주세요.")
        List<@NotNull(message = "문제 id는 비어 있을 수 없어요.") Long> wrongQuestionIds) {
}
