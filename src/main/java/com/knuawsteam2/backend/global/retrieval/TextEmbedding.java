package com.knuawsteam2.backend.global.retrieval;

/** 임베딩 결과. {@code truncated}는 입력이 모델 한도를 넘어 잘렸는지 나타낸다. */
public record TextEmbedding(float[] values, boolean truncated) {}
