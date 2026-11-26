package com.knuawsteam2.backend.qa;

import java.util.List;

/** 모델이 만든 답 초안. 인용은 아직 검증 전이다. */
public record QaDraft(boolean grounded, String answer, List<String> quotes) {}
