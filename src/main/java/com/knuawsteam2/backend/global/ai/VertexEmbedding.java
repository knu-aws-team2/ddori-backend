package com.knuawsteam2.backend.global.ai;

/** 임베딩 결과. truncated는 입력이 길어 Vertex가 잘라서 계산했다는 뜻이다. */
public record VertexEmbedding(float[] values, boolean truncated) {
}
