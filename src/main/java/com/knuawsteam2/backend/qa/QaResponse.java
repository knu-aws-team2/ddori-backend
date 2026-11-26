package com.knuawsteam2.backend.qa;

import java.util.List;

public record QaResponse(String answer, boolean grounded, List<QaSource> sources) {

    public static final String NOT_GROUNDED_ANSWER = "잘 모르겠어요. 확실하지 않은 내용은 가까운 어른에게 물어봐요.";

    public static QaResponse notGrounded() {
        return new QaResponse(NOT_GROUNDED_ANSWER, false, List.of());
    }
}
