package com.knuawsteam2.backend.qa;

import java.util.List;

/** 답의 근거 출처 한 곳. quotes 는 그 출처 원문에서 찾은 인용이다. */
public record QaSource(String title, String fileName, String sourceUrl, List<String> quotes) {}
