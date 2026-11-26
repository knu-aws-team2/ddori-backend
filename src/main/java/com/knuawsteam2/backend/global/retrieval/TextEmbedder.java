package com.knuawsteam2.backend.global.retrieval;

/** 글을 벡터로 바꾸는 이음새. {@code title}은 문서 임베딩에서만 쓰고 질문은 null 이다. */
public interface TextEmbedder {

    TextEmbedding embed(String text, EmbeddingTask task, String title);
}
