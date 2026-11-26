package com.knuawsteam2.backend.global.retrieval;

/**
 * 근거 검색 결과 조각. {@code sourceUri}는 알 수 없으면 null이다.
 * {@code sourceTitle}과 {@code sourceUrl}은 원문 문서의 제목과 주소이고, 모르면 null이다.
 */
public record RetrievedChunk(String text, String sourceUri, double score, String sourceTitle, String sourceUrl) {

    public RetrievedChunk(String text, String sourceUri, double score) {
        this(text, sourceUri, score, null, null);
    }
}
