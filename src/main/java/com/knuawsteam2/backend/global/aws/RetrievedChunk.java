package com.knuawsteam2.backend.global.aws;

/** Knowledge Base 검색 결과 조각. {@code sourceUri}는 알 수 없으면 null이다. */
public record RetrievedChunk(String text, String sourceUri, double score) {}
